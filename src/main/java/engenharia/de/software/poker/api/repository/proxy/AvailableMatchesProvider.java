package engenharia.de.software.poker.api.repository.proxy;

import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;

import java.util.List;

public interface AvailableMatchesProvider {
    List<Match> findAvailableMatches(MatchStatus status);
    default void invalidateCache() { }
}
