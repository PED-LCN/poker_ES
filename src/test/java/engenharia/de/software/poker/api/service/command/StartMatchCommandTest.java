package engenharia.de.software.poker.api.service.command;

import engenharia.de.software.poker.api.dto.match.ApiResponse;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.NotEnoughPlayersException;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.service.CardDistributionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StartMatchCommandTest {

    @Mock
    private MatchRepository matchRepository;

    @Mock
    private CardDistributionService cardDistributionService;

    @Mock
    private Match match;

    @Mock
    private Match otherMatch;

    @Mock
    private PokerTable pokerTable;

    @Mock
    private Player creator;

    @Mock
    private Player guest;

    @Test
    @DisplayName("Should start match, save and distribute initial round cards when all US12 rules pass")
    void shouldExecuteStartMatchSuccessfully() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(match));
        when(match.getCreator()).thenReturn(creator);
        when(creator.getId()).thenReturn(1L);
        when(creator.getMatch()).thenReturn(match);
        when(match.getId()).thenReturn(10L);
        when(match.getPokerTable()).thenReturn(pokerTable);
        when(pokerTable.getPlayers()).thenReturn(List.of(creator, guest));
        when(pokerTable.getMinPlayersToStart()).thenReturn(2);
        when(matchRepository.save(match)).thenReturn(match);

        StartMatchCommand command = new StartMatchCommand(10L, 1L, matchRepository, cardDistributionService);
        ApiResponse response = command.execute();

        assertTrue(response.success());
        assertEquals("Match started and cards distributed successfully.", response.message());
        verify(match).validateCanStart();
        verify(match).start();
        verify(matchRepository).save(match);
        verify(cardDistributionService).createAndDistributeInitialRound(match);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when match does not exist")
    void shouldThrowWhenMatchNotFound() {
        when(matchRepository.findById(99L)).thenReturn(Optional.empty());

        StartMatchCommand command = new StartMatchCommand(99L, 1L, matchRepository, cardDistributionService);

        assertThrows(ResourceNotFoundException.class, command::execute);
        verify(cardDistributionService, never()).createAndDistributeInitialRound(any());
    }

    @Test
    @DisplayName("Should throw InvalidMatchStateException when match state rejects starting")
    void shouldThrowWhenMatchStateIsInvalid() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(match));
        doThrow(new InvalidMatchStateException("Match already started.")).when(match).validateCanStart();

        StartMatchCommand command = new StartMatchCommand(10L, 1L, matchRepository, cardDistributionService);

        assertThrows(InvalidMatchStateException.class, command::execute);
        verify(match, never()).start();
        verify(cardDistributionService, never()).createAndDistributeInitialRound(any());
    }

    @Test
    @DisplayName("Should throw UnauthorizedActionException when requester is not the creator")
    void shouldThrowWhenRequesterIsNotCreator() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(match));
        when(match.getCreator()).thenReturn(creator);
        when(creator.getId()).thenReturn(1L);

        StartMatchCommand command = new StartMatchCommand(10L, 50L, matchRepository, cardDistributionService);

        assertThrows(UnauthorizedActionException.class, command::execute);
        verify(match, never()).start();
        verify(cardDistributionService, never()).createAndDistributeInitialRound(any());
    }

    @Test
    @DisplayName("Should throw UnauthorizedActionException when creator belongs to a different match")
    void shouldThrowWhenCreatorBelongsToDifferentMatch() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(match));
        when(match.getCreator()).thenReturn(creator);
        when(creator.getId()).thenReturn(1L);
        when(creator.getMatch()).thenReturn(otherMatch);
        when(otherMatch.getId()).thenReturn(20L);

        StartMatchCommand command = new StartMatchCommand(10L, 1L, matchRepository, cardDistributionService);

        assertThrows(UnauthorizedActionException.class, command::execute);
        verify(match, never()).start();
        verify(cardDistributionService, never()).createAndDistributeInitialRound(any());
    }

    @Test
    @DisplayName("Should throw NotEnoughPlayersException when players count is below minimum")
    void shouldThrowWhenNotEnoughPlayers() {
        when(matchRepository.findById(10L)).thenReturn(Optional.of(match));
        when(match.getCreator()).thenReturn(creator);
        when(creator.getId()).thenReturn(1L);
        when(creator.getMatch()).thenReturn(match);
        when(match.getId()).thenReturn(10L);
        when(match.getPokerTable()).thenReturn(pokerTable);
        when(pokerTable.getPlayers()).thenReturn(List.of(creator));
        when(pokerTable.getMinPlayersToStart()).thenReturn(2);

        StartMatchCommand command = new StartMatchCommand(10L, 1L, matchRepository, cardDistributionService);

        assertThrows(NotEnoughPlayersException.class, command::execute);
        verify(match, never()).start();
        verify(matchRepository, never()).save(any());
        verify(cardDistributionService, never()).createAndDistributeInitialRound(any());
    }
}