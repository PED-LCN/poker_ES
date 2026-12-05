package engenharia.de.software.poker.api.repository.proxy;

import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.repository.MatchRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
@Primary
public class MatchRepositoryCacheProxy implements AvailableMatchesProvider {

    private static final Duration CACHE_TTL = Duration.ofSeconds(60);

    private final AvailableMatchesProvider realProvider;
    private final Clock clock;
    private final Map<MatchStatus, CacheEntry> cache = new EnumMap<>(MatchStatus.class);
    private record CacheEntry(List<Match> matches, Instant fetchedAt) { }

    @Autowired
    public MatchRepositoryCacheProxy(AvailableMatchesProvider realProvider) {
        this(realProvider, Clock.systemUTC());
    }

    public MatchRepositoryCacheProxy(AvailableMatchesProvider realProvider, Clock clock) {
        this.realProvider = realProvider;
        this.clock = clock;
    }

    @Override
    public synchronized List<Match> findAvailableMatches(MatchStatus status) {
        Instant now = clock.instant();
        CacheEntry cached = cache.get(status);
        if (cached != null && Duration.between(cached.fetchedAt(), now).compareTo(CACHE_TTL) < 0) {
            return cached.matches();
        }

        List<Match> matches = List.copyOf(realProvider.findAvailableMatches(status));
        cache.put(status, new CacheEntry(matches, now));
        return matches;
    }

    @Override
    public synchronized void invalidateCache() {
        cache.clear();
    }
}