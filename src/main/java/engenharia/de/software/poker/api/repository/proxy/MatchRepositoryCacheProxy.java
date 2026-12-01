package engenharia.de.software.poker.api.repository.proxy;

import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.repository.MatchRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
public class MatchRepositoryCacheProxy {

    private static final Duration CACHE_TTL = Duration.ofSeconds(60);

    private final MatchRepository realRepository;
    private final Clock clock;

    private List<Match> cachedAvailableMatches;
    private Instant lastFetchTime;

    public MatchRepositoryCacheProxy(MatchRepository realRepository) {
        this(realRepository, Clock.systemUTC());
    }

    public MatchRepositoryCacheProxy(MatchRepository realRepository, Clock clock) {
        this.realRepository = realRepository;
        this.clock = clock;
    }

    public List<Match> findAvailableMatches(MatchStatus status) {
        Instant now = clock.instant();
        if (cachedAvailableMatches != null && lastFetchTime != null
                && Duration.between(lastFetchTime, now).compareTo(CACHE_TTL) < 0) {
            return cachedAvailableMatches;
        }

        List<Match> matches = realRepository.findByState(status);
        cachedAvailableMatches = matches.stream()
                .filter(match -> match.getPokerTable() != null && match.getPokerTable().isAvailable())
                .toList();
        lastFetchTime = now;
        return cachedAvailableMatches;
    }

    public void invalidarCache() {
        this.cachedAvailableMatches = null;
        this.lastFetchTime = null;
    }
}