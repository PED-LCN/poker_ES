package engenharia.de.software.poker.api.service.command;

import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchCommandInvokerTest {

    private MatchCommandInvoker invoker;

    @Mock
    private MatchCommand<String> command;

    @BeforeEach
    void setUp() {
        invoker = new MatchCommandInvoker();
    }

    @Test
    @DisplayName("Should execute command and record it in execution history")
    void shouldInvokeCommandAndRecordHistory() {
        when(command.execute()).thenReturn("OK");
        when(command.getCommandName()).thenReturn("START_MATCH[matchId=10, requestingPlayerId=1]");

        String result = invoker.invoke(command);

        assertEquals("OK", result);
        assertEquals(1, invoker.getExecutionHistory().size());
        assertEquals("START_MATCH[matchId=10, requestingPlayerId=1]",
                invoker.getExecutionHistory().getFirst().commandName());
        verify(command).execute();
    }

    @Test
    @DisplayName("Should propagate exception and not record failed command in history")
    void shouldNotRecordFailedCommandInHistory() {
        when(command.execute()).thenThrow(new UnauthorizedActionException("Forbidden"));

        assertThrows(UnauthorizedActionException.class, () -> invoker.invoke(command));
        assertTrue(invoker.getExecutionHistory().isEmpty());
    }

    @Test
    @DisplayName("Should keep only the most recent executions in history")
    void shouldEvictOldExecutionsWhenHistoryIsFull() {
        AtomicInteger commandNumber = new AtomicInteger();
        when(command.execute()).thenReturn("OK");
        when(command.getCommandName()).thenAnswer(invocation -> "command-" + commandNumber.getAndIncrement());

        for (int i = 0; i < 1_001; i++) {
            invoker.invoke(command);
        }

        assertEquals(1_000, invoker.getExecutionHistory().size());
        assertEquals("command-1", invoker.getExecutionHistory().getFirst().commandName());
        assertEquals("command-1000", invoker.getExecutionHistory().getLast().commandName());
    }
}