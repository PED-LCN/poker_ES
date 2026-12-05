package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerRound;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PokerRoundServiceTest {
    @Mock PokerRoundRepository roundRepository;
    private PokerRoundService service;

    @BeforeEach
    void setUp() {
        service = new PokerRoundService(roundRepository);
    }

    @Test
    void creatorCanFinishRoundAfterCardsWereDealt() {
        PokerRound round = roundIn(RoundStatus.EM_ANDAMENTO, true);
        when(roundRepository.findById(7L)).thenReturn(Optional.of(round));

        var response = service.finishRound(7L, 10L);

        assertTrue(response.success());
        assertEquals(RoundStatus.FINALIZADA, round.getStatus());
        verify(roundRepository).save(round);
    }

    @Test
    void anotherPlayerCannotFinishRound() {
        PokerRound round = roundIn(RoundStatus.EM_ANDAMENTO, true);
        when(roundRepository.findById(7L)).thenReturn(Optional.of(round));

        assertThrows(UnauthorizedActionException.class, () -> service.finishRound(7L, 11L));

        assertEquals(RoundStatus.EM_ANDAMENTO, round.getStatus());
        verify(roundRepository, never()).save(any());
    }

    @Test
    void roundCannotFinishBeforeCardsAreDealt() {
        PokerRound round = roundIn(RoundStatus.AGUARDANDO_DISTRIBUICAO, false);
        when(roundRepository.findById(7L)).thenReturn(Optional.of(round));

        assertThrows(InvalidMatchStateException.class, () -> service.finishRound(7L, 10L));

        verify(roundRepository, never()).save(any());
    }

    @Test
    void alreadyFinishedRoundCannotFinishAgain() {
        PokerRound round = roundIn(RoundStatus.FINALIZADA, true);
        when(roundRepository.findById(7L)).thenReturn(Optional.of(round));

        assertThrows(InvalidMatchStateException.class, () -> service.finishRound(7L, 10L));

        verify(roundRepository, never()).save(any());
    }

    private PokerRound roundIn(RoundStatus status, boolean dealt) {
        Player creator = new Player(10L);
        Match match = new Match(3L, MatchStatus.IN_PROGRESS, null, creator);
        creator.setMatch(match);
        return PokerRound.builder().id(7L).match(match).status(status).cardsDealt(dealt).build();
    }
}
