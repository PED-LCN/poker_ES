package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.dto.match.CreateMatchRequest;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.model.entity.*;
import engenharia.de.software.poker.api.repository.*;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchServiceCreateMatchTest {
    @Mock MatchRepository matches;
    @Mock AvailableMatchesProvider cache;
    @Mock PlayerRepository players;
    @Mock UserRepository users;
    @Mock CardDistributionService cards;
    @Mock PokerRoundRepository rounds;
    MatchService service;

    @BeforeEach void setUp() {
        service = new MatchService(matches, cache, players, users, cards, rounds);
    }

    @Test void createsWaitingMatchAndCreatorPlayer() {
        User user = mock(User.class);
        List<Boolean> saveSnapshots = new ArrayList<>();
        when(users.findById(5L)).thenReturn(Optional.of(user));
        when(matches.save(any(Match.class))).thenAnswer(invocation -> {
            Match match = invocation.getArgument(0);
            saveSnapshots.add(match.getCreator() != null && match.getPokerTable().getPlayers().size() == 1
                    && match.getPokerTable().getMatch() == match
                    && match.getPokerTable().getMinPlayersToStart() == 2
                    && match.getPokerTable().getMaxPlayers() == 6);
            ReflectionTestUtils.setField(match, "id", 42L);
            return match;
        });
        when(players.save(any(Player.class))).thenAnswer(invocation -> {
            Player player = invocation.getArgument(0);
            ReflectionTestUtils.setField(player, "id", 51L);
            return player;
        });

        var response = service.createMatch(new CreateMatchRequest(5L, 2, 6));

        assertTrue(response.success());
        assertEquals(42L, response.matchId());
        assertEquals(51L, response.playerId());
        assertEquals(List.of(false, true), saveSnapshots);
        verify(matches, times(2)).save(any(Match.class));
        verify(players).save(argThat(p -> p.getUser() == user && p.getMatch().getId().equals(42L)));
    }

    @Test void rejectsUnknownCreator() {
        when(users.findById(5L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.createMatch(new CreateMatchRequest(5L, 2, 6)));
        verifyNoInteractions(matches, players);
    }

    @Test void rejectsMinPlayersAboveMaxPlayers() {
        assertThrows(ResponseStatusException.class,
                () -> service.createMatch(new CreateMatchRequest(5L, 6, 4)));
        verifyNoInteractions(users, matches, players);
    }

    @Test void rejectsLimitsOutsidePokerTableCapacity() {
        assertThrows(ResponseStatusException.class,
                () -> service.createMatch(new CreateMatchRequest(5L, 2, 10)));
        verifyNoInteractions(users, matches, players);
    }
}
