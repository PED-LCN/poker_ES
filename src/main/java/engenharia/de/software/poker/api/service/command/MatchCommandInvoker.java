package engenharia.de.software.poker.api.service.command;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

@Component
public class MatchCommandInvoker {

    private static final int MAX_HISTORY_SIZE = 1_000;

    private final Deque<CommandExecutionRecord> executionHistory = new ArrayDeque<>();

    public <R> R invoke(MatchCommand<R> command) {
        R result = command.execute();
        String name = command.getCommandName();
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()
                && org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            recordExecution(new CommandExecutionRecord(name, LocalDateTime.now()));
                        }
                    });
        } else {
            recordExecution(new CommandExecutionRecord(name, LocalDateTime.now()));
        }
        return result;
    }

    private synchronized void recordExecution(CommandExecutionRecord record) {
        executionHistory.addLast(record);
        if (executionHistory.size() > MAX_HISTORY_SIZE) {
            executionHistory.removeFirst();
        }
    }

    public synchronized List<CommandExecutionRecord> getExecutionHistory() {
        return List.copyOf(executionHistory);
    }

    public synchronized void clearHistory() {
        executionHistory.clear();
    }
}