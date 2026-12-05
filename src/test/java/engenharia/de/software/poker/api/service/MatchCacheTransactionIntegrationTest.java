package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.model.entity.User;
import engenharia.de.software.poker.api.dto.match.CreateMatchRequest;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import engenharia.de.software.poker.api.repository.proxy.MatchRepositoryCacheProxy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(MatchCacheTransactionIntegrationTest.TestConfiguration.class)
class MatchCacheTransactionIntegrationTest {

    @Autowired private MatchRepository matchRepository;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private MatchService matchService;
    @Autowired private MutableAvailableMatchesProvider backingProvider;
    @Autowired private MatchRepositoryCacheProxy cacheProxy;
    @Autowired private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        reset(matchRepository, playerRepository, userRepository);
        cacheProxy.invalidateCache();
        jdbcTemplate.update("DELETE FROM cache_test_matches");
        jdbcTemplate.update("INSERT INTO cache_test_matches (match_id, status) VALUES (?, ?)",
                3L, MatchStatus.WAITING_PLAYERS.name());
        backingProvider.resetQueryCount();
        when(matchRepository.findById(3L)).thenReturn(Optional.of(matchIn(MatchStatus.WAITING_PLAYERS)));
        when(userRepository.findById(20L)).thenReturn(Optional.of(new User()));
        when(playerRepository.save(any(Player.class))).thenAnswer(invocation -> invocation.<Player>getArgument(0));
    }

    @Test
    void invalidatesAfterOuterTransactionCommitsSoPostCommitReadReloadsMatches() {
        List<Match> cachedBeforeJoin = cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        assertEquals(1, backingProvider.queryCount());

        transactionTemplate.executeWithoutResult(status -> {
            matchService.joinMatch(3L, 20L);

            // Reads before commit must continue to see the cached snapshot.
            assertSame(cachedBeforeJoin, cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS));
            assertEquals(1, backingProvider.queryCount());

            jdbcTemplate.update("DELETE FROM cache_test_matches WHERE match_id = ?", 3L);
        });

        assertTrue(cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS).isEmpty());
        assertEquals(2, backingProvider.queryCount());
    }

    @Test
    void rollbackDoesNotEvictCacheOrCauseAnUnnecessaryReload() {
        List<Match> cachedBeforeJoin = cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);

        transactionTemplate.executeWithoutResult(status -> {
            matchService.joinMatch(3L, 20L);
            jdbcTemplate.update("DELETE FROM cache_test_matches WHERE match_id = ?", 3L);
            status.setRollbackOnly();
        });

        assertSame(cachedBeforeJoin, cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS));
        assertEquals(1, backingProvider.queryCount());
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cache_test_matches", Integer.class));
    }

    @Test
    void createMatchInvalidatesCacheAfterCommitAndReloadsCreatedMatch() {
        List<Match> cachedBeforeCreate = cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        stubCreateMatchPersistence(77L);

        transactionTemplate.executeWithoutResult(status -> {
            matchService.createMatch(new CreateMatchRequest(20L, 2, 6));
            assertSame(cachedBeforeCreate, cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS));
            assertEquals(1, backingProvider.queryCount());
        });

        List<Match> refreshed = cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        assertEquals(2, refreshed.size());
        assertEquals(2, backingProvider.queryCount());
    }

    @Test
    void rollbackOfCreateMatchKeepsCacheAndDatabaseSnapshotUnchanged() {
        List<Match> cachedBeforeCreate = cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        stubCreateMatchPersistence(77L);

        transactionTemplate.executeWithoutResult(status -> {
            matchService.createMatch(new CreateMatchRequest(20L, 2, 6));
            status.setRollbackOnly();
        });

        assertSame(cachedBeforeCreate, cacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS));
        assertEquals(1, backingProvider.queryCount());
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cache_test_matches", Integer.class));
    }

    private void stubCreateMatchPersistence(long createdMatchId) {
        when(matchRepository.save(any(Match.class))).thenAnswer(invocation -> {
            Match match = invocation.getArgument(0);
            if (match.getId() == null) {
                ReflectionTestUtils.setField(match, "id", createdMatchId);
                jdbcTemplate.update("INSERT INTO cache_test_matches (match_id, status) VALUES (?, ?)",
                        createdMatchId, MatchStatus.WAITING_PLAYERS.name());
            }
            return match;
        });
        when(playerRepository.save(any(Player.class))).thenAnswer(invocation -> {
            Player player = invocation.getArgument(0);
            ReflectionTestUtils.setField(player, "id", 51L);
            return player;
        });
    }

    private Match matchIn(MatchStatus state) {
        PokerTable table = new PokerTable();
        Player creator = new Player(10L);
        Match match = new Match(3L, state, table, creator);
        creator.setMatch(match);
        table.getPlayers().add(creator);
        return match;
    }

    @Configuration
    @EnableTransactionManagement
    static class TestConfiguration {
        @Bean
        EmbeddedDatabase dataSource() {
            EmbeddedDatabase database = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).build();
            new JdbcTemplate(database).execute("CREATE TABLE cache_test_matches (match_id BIGINT PRIMARY KEY, status VARCHAR(40) NOT NULL)");
            return database;
        }

        @Bean JdbcTemplate jdbcTemplate(DataSource dataSource) { return new JdbcTemplate(dataSource); }

        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
            return new TransactionTemplate(transactionManager);
        }

        @Bean MatchRepository matchRepository() { return mock(MatchRepository.class); }
        @Bean PlayerRepository playerRepository() { return mock(PlayerRepository.class); }
        @Bean UserRepository userRepository() { return mock(UserRepository.class); }
        @Bean PokerRoundRepository pokerRoundRepository() { return mock(PokerRoundRepository.class); }
        @Bean CardDistributionService cardDistributionService() { return mock(CardDistributionService.class); }

        @Bean
        MutableAvailableMatchesProvider backingProvider(JdbcTemplate jdbcTemplate) {
            return new MutableAvailableMatchesProvider(jdbcTemplate);
        }

        @Bean
        MatchRepositoryCacheProxy cacheProxy(MutableAvailableMatchesProvider backingProvider) {
            return new MatchRepositoryCacheProxy(backingProvider);
        }

        @Bean
        AvailableMatchesProvider availableMatchesProvider(MatchRepositoryCacheProxy cacheProxy) {
            return cacheProxy;
        }

        @Bean
        MatchService matchService(MatchRepository matchRepository,
                                  AvailableMatchesProvider availableMatchesProvider,
                                  PlayerRepository playerRepository,
                                  UserRepository userRepository,
                                  CardDistributionService cardDistributionService,
                                  PokerRoundRepository pokerRoundRepository) {
            return new MatchService(matchRepository, availableMatchesProvider, playerRepository, userRepository,
                    cardDistributionService, pokerRoundRepository);
        }
    }

    static class MutableAvailableMatchesProvider implements AvailableMatchesProvider {
        private final JdbcTemplate jdbcTemplate;
        private final AtomicInteger queryCount = new AtomicInteger();

        MutableAvailableMatchesProvider(JdbcTemplate jdbcTemplate) {
            this.jdbcTemplate = jdbcTemplate;
        }

        @Override
        public List<Match> findAvailableMatches(MatchStatus status) {
            queryCount.incrementAndGet();
            return jdbcTemplate.query("SELECT match_id FROM cache_test_matches WHERE status = ?",
                    (resultSet, rowNum) -> new Match(resultSet.getLong("match_id"), status, new PokerTable(), null),
                    status.name());
        }

        int queryCount() {
            return queryCount.get();
        }

        void resetQueryCount() {
            queryCount.set(0);
        }
    }
}
