package engenharia.de.software.poker.api.service.command;

import java.time.LocalDateTime;

public record CommandExecutionRecord(String commandName, LocalDateTime executedAt) {}