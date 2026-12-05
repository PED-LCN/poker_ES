package engenharia.de.software.poker.api.service.command;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class MatchCommandInvoker {

    private final List<CommandExecutionRecord> executionHistory = new CopyOnWriteArrayList<>();

    public <R> R invoke(MatchCommand<R> command) {
        R result = command.execute();
        executionHistory.add(new CommandExecutionRecord(command.getCommandName(), LocalDateTime.now()));
        return result;
    }

    public List<CommandExecutionRecord> getExecutionHistory() {
        return Collections.unmodifiableList(executionHistory);
    }

    public void clearHistory() {
        executionHistory.clear();
    }
}