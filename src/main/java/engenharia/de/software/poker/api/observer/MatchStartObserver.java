package engenharia.de.software.poker.api.observer;

import engenharia.de.software.poker.api.model.entity.Match;

public interface MatchStartObserver {
    void onMatchStarted(Match match);
}