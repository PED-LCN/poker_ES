package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.MatchAlreadyStartedException;
import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchServiceStateTest {
    @Mock MatchRepository matchRepository;
    @Mock PlayerRepository playerRepository;
    @Mock UserRepository userRepository;
    @Mock CardDistributionService cardDistributionService;
    @Mock PokerRoundRepository pokerRoundRepository;
    @Mock AvailableMatchesProvider availableMatchesProvider;
    private MatchService service;

    @BeforeEach
    void setUp() {
        service = new MatchService(matchRepository, availableMatchesProvider, playerRepository,
                userRepository, cardDistributionService, pokerRoundRepository);
    }

    @Test
    void startThroughServiceTransitionsToInProgressAndDistributesCards() {
        Match match = matchIn(MatchStatus.WAITING_PLAYERS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));
        when(matchRepository.save(match)).thenReturn(match);

        var round = engenharia.de.software.poker.api.model.entity.PokerRound.builder().id(91L).match(match).build();
        when(pokerRoundRepository.findFirstByMatchIdOrderByIdDesc(3L)).thenReturn(Optional.of(round));
        var result = service.startMatch(3L, 10L);

        assertEquals(91L, result.roundId());
        assertTrue(result.success());
        assertEquals(MatchStatus.IN_PROGRESS, match.getState());
        verify(cardDistributionService).createAndDistributeInitialRound(match);
    }

    @Test
    void startDefersAvailableMatchesCacheInvalidationUntilTransactionCommits() {
        Match match = matchIn(MatchStatus.WAITING_PLAYERS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));
        when(matchRepository.save(match)).thenReturn(match);
        TransactionSynchronizationManager.initSynchronization();

        try {
            service.startMatch(3L, 10L);

            verify(availableMatchesProvider, never()).invalidateCache();
            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
            }
            verify(availableMatchesProvider).invalidateCache();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void joinThroughServiceRejectsAnInProgressMatchBeforeCreatingAPlayer() {
        Match match = matchIn(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));

        assertThrows(MatchAlreadyStartedException.class, () -> service.joinMatch(3L, 20L));

        verifyNoInteractions(userRepository, playerRepository);
    }

    @Test
    void creatorCanFinishWhenEveryRoundIsFinished() {
        Match match = matchIn(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));
        when(pokerRoundRepository.existsByMatchId(3L)).thenReturn(true);
        when(pokerRoundRepository.existsByMatchIdAndStatusNot(3L, RoundStatus.FINALIZADA)).thenReturn(false);

        var result = service.finishMatch(3L, 10L);

        assertTrue(result.success());
        assertEquals(MatchStatus.FINISHED, match.getState());
        verify(matchRepository).save(match);
    }

    @Test
    void finishingMatchDefersAvailableMatchesCacheInvalidationUntilTransactionCommits() {
        Match match = matchIn(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));
        when(pokerRoundRepository.existsByMatchId(3L)).thenReturn(true);
        when(pokerRoundRepository.existsByMatchIdAndStatusNot(3L, RoundStatus.FINALIZADA)).thenReturn(false);
        TransactionSynchronizationManager.initSynchronization();

        try {
            service.finishMatch(3L, 10L);

            verify(availableMatchesProvider, never()).invalidateCache();
            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
            }
            verify(availableMatchesProvider).invalidateCache();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void cannotFinishWhileAnyRoundIsStillInProgress() {
        Match match = matchIn(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));
        when(pokerRoundRepository.existsByMatchId(3L)).thenReturn(true);
        when(pokerRoundRepository.existsByMatchIdAndStatusNot(3L, RoundStatus.FINALIZADA)).thenReturn(true);

        assertThrows(InvalidMatchStateException.class, () -> service.finishMatch(3L, 10L));

        assertEquals(MatchStatus.IN_PROGRESS, match.getState());
        verify(matchRepository, never()).save(any());
    }

    @Test
    void cannotFinishWithoutAnyRound() {
        Match match = matchIn(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));

        assertThrows(InvalidMatchStateException.class, () -> service.finishMatch(3L, 10L));

        verify(matchRepository, never()).save(any());
    }

    @Test
    void onlyCreatorCanFinish() {
        Match match = matchIn(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));

        assertThrows(UnauthorizedActionException.class, () -> service.finishMatch(3L, 11L));

        verifyNoInteractions(pokerRoundRepository);
        verify(matchRepository, never()).save(any());
    }

    @Test
    void finishedMatchCannotBeFinishedAgain() {
        Match match = matchIn(MatchStatus.FINISHED);
        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));

        assertThrows(InvalidMatchStateException.class, () -> service.finishMatch(3L, 10L));

        verifyNoInteractions(pokerRoundRepository);
    }

    private Match matchIn(MatchStatus status) {
        PokerTable table = new PokerTable();
        Player creator = new Player(10L);
        Match match = new Match(3L, status, table, creator);
        creator.setMatch(match);
        table.getPlayers().add(creator);
        table.getPlayers().add(new Player(11L));
        return match;
    }
}
