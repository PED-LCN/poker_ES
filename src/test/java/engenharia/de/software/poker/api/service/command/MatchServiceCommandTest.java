package engenharia.de.software.poker.api.service.command;

import engenharia.de.software.poker.api.dto.match.ApiResponse;
import engenharia.de.software.poker.api.dto.match.MatchEntryResponse;
import engenharia.de.software.poker.api.exception.TableFullException;
import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import engenharia.de.software.poker.api.service.CardDistributionService;
import engenharia.de.software.poker.api.service.MatchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchServiceCommandTest {

    @Mock
    private MatchRepository matchRepository;

    @Mock
    private AvailableMatchesProvider availableMatchesProvider;

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CardDistributionService cardDistributionService;

    @Mock
    private PokerRoundRepository pokerRoundRepository;

    @Mock
    private MatchCommandInvoker commandInvoker;

    private MatchService matchService;

    @BeforeEach
    void setUp() {
        matchService = new MatchService(
                matchRepository,
                availableMatchesProvider,
                playerRepository,
                userRepository,
                cardDistributionService,
                pokerRoundRepository,
                commandInvoker
        );
    }

    @Test
    @DisplayName("US10: Should invoke JoinMatchCommand and invalidate cache on success")
    void shouldDelegateJoinMatchToInvokerAndInvalidateCache() {
        MatchEntryResponse expected = new MatchEntryResponse(true, "Player successfully joined the match.", 1L, 50L);
        when(commandInvoker.invoke(any(JoinMatchCommand.class))).thenReturn(expected);

        MatchEntryResponse actual = matchService.joinMatch(1L, 10L);

        assertEquals(expected, actual);
        verify(commandInvoker).invoke(any(JoinMatchCommand.class));
        verify(availableMatchesProvider).invalidateCache();
    }

    @Test
    @DisplayName("US10: Should not invalidate cache when JoinMatchCommand fails")
    void shouldNotInvalidateCacheWhenJoinMatchFails() {
        when(commandInvoker.invoke(any(JoinMatchCommand.class)))
                .thenThrow(new TableFullException("Cannot join. The table is full."));

        assertThrows(TableFullException.class, () -> matchService.joinMatch(1L, 10L));

        verify(availableMatchesProvider, never()).invalidateCache();
    }

    @Test
    @DisplayName("US12: Should invoke StartMatchCommand and invalidate cache on success")
    void shouldDelegateStartMatchToInvokerAndInvalidateCache() {
        ApiResponse expected = new ApiResponse(true, "Match started and cards distributed successfully.");
        when(commandInvoker.invoke(any(StartMatchCommand.class))).thenReturn(expected);

        ApiResponse actual = matchService.startMatch(10L, 1L);

        assertEquals(expected, actual);
        verify(commandInvoker).invoke(any(StartMatchCommand.class));
        verify(availableMatchesProvider).invalidateCache();
    }

    @Test
    @DisplayName("US12: Should not invalidate cache when StartMatchCommand fails")
    void shouldNotInvalidateCacheWhenStartMatchFails() {
        when(commandInvoker.invoke(any(StartMatchCommand.class)))
                .thenThrow(new UnauthorizedActionException("Only the match creator can change the match state."));

        assertThrows(UnauthorizedActionException.class, () -> matchService.startMatch(10L, 99L));

        verify(availableMatchesProvider, never()).invalidateCache();
    }
}