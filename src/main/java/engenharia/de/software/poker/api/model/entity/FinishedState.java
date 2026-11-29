package engenharia.de.software.poker.api.model.entity;

import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.MatchAlreadyStartedException;

public final class FinishedState implements MatchState {
    @Override public void validateCanJoin() {
        throw new MatchAlreadyStartedException("Cannot join. The match has already started or finished.");
    }
    @Override public void validateCanStart() {
        throw new InvalidMatchStateException("Match is already in progress or finished.");
    }
    @Override public void start(Match match) { validateCanStart(); }
    @Override public void finish(Match match) {
        throw new InvalidMatchStateException("The match is already finished.");
    }
}
