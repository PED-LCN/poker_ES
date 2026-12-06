package engenharia.de.software.poker.api.service.command;

public interface MatchCommand<R> {
    R execute();
    String getCommandName();
}