package engenharia.de.software.poker.api.model.entity;

import engenharia.de.software.poker.api.exception.InvalidMatchStateException;

public final class WaitingPlayersState implements MatchState {
    @Override public void validateCanJoin() { }
    @Override public void validateCanStart() { }
    @Override public void start(Match match) { match.setState(MatchStatus.IN_PROGRESS); }
    @Override public void finish(Match match) {
        throw new InvalidMatchStateException("A match must be in progress before it can finish.");
    }
}
