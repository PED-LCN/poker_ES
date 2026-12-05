package engenharia.de.software.poker.api.service.command;

import engenharia.de.software.poker.api.dto.match.MatchEntryResponse;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.MatchAlreadyStartedException;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.exception.TableFullException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.model.entity.User;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JoinMatchCommandTest {

    @Mock
    private MatchRepository matchRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private Match match;

    @Mock
    private PokerTable pokerTable;

    @Mock
    private User user;

    @Mock
    private Player savedPlayer;

    @Test
    @DisplayName("Should create player, add to table and save match when all US10 rules pass")
    void shouldExecuteJoinMatchSuccessfully() {
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(playerRepository.existsByMatchIdAndUserId(1L, 10L)).thenReturn(false);
        when(match.getPokerTable()).thenReturn(pokerTable);
        when(pokerTable.isAvailable()).thenReturn(true);
        when(playerRepository.save(any(Player.class))).thenReturn(savedPlayer);
        when(savedPlayer.getId()).thenReturn(50L);

        JoinMatchCommand command = new JoinMatchCommand(1L, 10L, matchRepository, userRepository, playerRepository);
        MatchEntryResponse response = command.execute();

        assertTrue(response.success());
        assertEquals(1L, response.matchId());
        assertEquals(50L, response.playerId());

        ArgumentCaptor<Player> playerCaptor = ArgumentCaptor.forClass(Player.class);
        verify(playerRepository).save(playerCaptor.capture());
        assertSame(user, playerCaptor.getValue().getUser());
        assertSame(match, playerCaptor.getValue().getMatch());

        verify(match).validateCanJoin();
        verify(pokerTable).addPlayer(savedPlayer);
        verify(matchRepository).save(match);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when match does not exist")
    void shouldThrowWhenMatchNotFound() {
        when(matchRepository.findById(99L)).thenReturn(Optional.empty());

        JoinMatchCommand command = new JoinMatchCommand(99L, 10L, matchRepository, userRepository, playerRepository);

        assertThrows(ResourceNotFoundException.class, command::execute);
        verify(userRepository, never()).findById(any());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw MatchAlreadyStartedException when match state rejects joining")
    void shouldThrowWhenMatchStateRejectsJoining() {
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        doThrow(new MatchAlreadyStartedException("Match already started.")).when(match).validateCanJoin();

        JoinMatchCommand command = new JoinMatchCommand(1L, 10L, matchRepository, userRepository, playerRepository);

        assertThrows(MatchAlreadyStartedException.class, command::execute);
        verify(userRepository, never()).findById(any());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user does not exist")
    void shouldThrowWhenUserNotFound() {
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(userRepository.findById(10L)).thenReturn(Optional.empty());

        JoinMatchCommand command = new JoinMatchCommand(1L, 10L, matchRepository, userRepository, playerRepository);

        assertThrows(ResourceNotFoundException.class, command::execute);
        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw InvalidMatchStateException when user has already joined the match")
    void shouldThrowWhenUserAlreadyJoined() {
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(playerRepository.existsByMatchIdAndUserId(1L, 10L)).thenReturn(true);

        JoinMatchCommand command = new JoinMatchCommand(1L, 10L, matchRepository, userRepository, playerRepository);

        assertThrows(InvalidMatchStateException.class, command::execute);
        verify(playerRepository, never()).save(any());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw TableFullException when poker table is full")
    void shouldThrowWhenTableIsFull() {
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(playerRepository.existsByMatchIdAndUserId(1L, 10L)).thenReturn(false);
        when(match.getPokerTable()).thenReturn(pokerTable);
        when(pokerTable.isAvailable()).thenReturn(false);

        JoinMatchCommand command = new JoinMatchCommand(1L, 10L, matchRepository, userRepository, playerRepository);

        assertThrows(TableFullException.class, command::execute);
        verify(playerRepository, never()).save(any());
        verify(matchRepository, never()).save(any());
    }
}