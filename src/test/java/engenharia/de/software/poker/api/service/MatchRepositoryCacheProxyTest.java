package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import engenharia.de.software.poker.api.repository.proxy.MatchRepositoryCacheProxy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class MatchRepositoryCacheProxyTest {
    @Test
    void cachesPerStatusUntilExpired() {
        AvailableMatchesProvider provider = mock(AvailableMatchesProvider.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        Match waiting = new Match();
        Match inProgress = new Match();
        when(provider.findAvailableMatches(MatchStatus.WAITING_PLAYERS)).thenReturn(List.of(waiting));
        when(provider.findAvailableMatches(MatchStatus.IN_PROGRESS)).thenReturn(List.of(inProgress));
        MatchRepositoryCacheProxy proxy = new MatchRepositoryCacheProxy(provider, clock);

        assertEquals(List.of(waiting), proxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS));
        assertEquals(List.of(waiting), proxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS));
        assertEquals(List.of(inProgress), proxy.findAvailableMatches(MatchStatus.IN_PROGRESS));
        verify(provider, times(1)).findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        verify(provider, times(1)).findAvailableMatches(MatchStatus.IN_PROGRESS);

        clock.advance(Duration.ofSeconds(61));
        proxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        verify(provider, times(2)).findAvailableMatches(MatchStatus.WAITING_PLAYERS);
    }

    @Test
    void invalidationForcesTheNextReadToReachTheProvider() {
        AvailableMatchesProvider provider = mock(AvailableMatchesProvider.class);
        when(provider.findAvailableMatches(MatchStatus.WAITING_PLAYERS)).thenReturn(List.of());
        MatchRepositoryCacheProxy proxy = new MatchRepositoryCacheProxy(provider,
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneId.of("UTC")));

        proxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        proxy.invalidateCache();
        proxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);

        verify(provider, times(2)).findAvailableMatches(MatchStatus.WAITING_PLAYERS);
    }

    private static final class MutableClock extends Clock {
        private Instant instant;
        private MutableClock(Instant instant) { this.instant = instant; }
        private void advance(Duration duration) { instant = instant.plus(duration); }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return instant; }
    }
}
