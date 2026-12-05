package engenharia.de.software.poker.api.observer;

import engenharia.de.software.poker.api.model.entity.Match;

public interface MatchStartSubject {
    void attach(MatchStartObserver observer);
    void detach(MatchStartObserver observer);
    void notifyMatchStarted(Match match);
}