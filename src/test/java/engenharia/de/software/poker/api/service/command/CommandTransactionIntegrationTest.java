package engenharia.de.software.poker.api.service.command;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CommandTransactionIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired engenharia.de.software.poker.api.service.MatchService matches;
    @Autowired engenharia.de.software.poker.api.service.RoundScoringService scoring;
    @Autowired MatchCommandInvoker springInvoker;
    @Autowired jakarta.persistence.EntityManager em;

    @Test
    void integratedCreateJoinStartAndScoreUsesRealObserversAndRollsBackHistory() {
        int historyBefore = springInvoker.getExecutionHistory().size();
        new TransactionTemplate(manager).executeWithoutResult(tx -> {
            Long creatorUser = insertUser("creator-"+java.util.UUID.randomUUID()).execute();
            Long guestUser = insertUser("guest-"+java.util.UUID.randomUUID()).execute();
            var created = matches.createMatch(new engenharia.de.software.poker.api.dto.match.CreateMatchRequest(creatorUser,2,6));
            matches.joinMatch(created.matchId(),guestUser);
            matches.startMatch(created.matchId(),created.playerId());
            em.flush();
            Long roundId = jdbc.queryForObject("select id from poker_rounds where match_id=?",Long.class,created.matchId());
            assertEquals(4,jdbc.queryForObject("select count(*) from dealt_cards where round_id=?",Integer.class,roundId));
            var result = scoring.finishRound(roundId,created.playerId());
            em.flush();
            assertFalse(result.winnerPlayerIds().isEmpty());
            assertEquals("FINALIZADA",result.status());
            assertTrue(matches.finishMatch(created.matchId(),created.playerId()).success());
            assertEquals(historyBefore,springInvoker.getExecutionHistory().size());
            tx.setRollbackOnly();
        });
        assertEquals(historyBefore,springInvoker.getExecutionHistory().size());
    }

    private MatchCommand<Long> insertUser(String name) {
        return new MatchCommand<>() {
            public Long execute() {
                return jdbc.queryForObject("insert into users(username,email,senha,role) values (?,?,'test','PLAYER') returning id",
                        Long.class, name, name+"@test.invalid");
            }
            public String getCommandName() { return "INSERT_TEST_USER"; }
        };
    }

    @Test
    void recordsOnlyAfterSuccessfulCommit() {
        var invoker = new MatchCommandInvoker();
        String name = "command-"+java.util.UUID.randomUUID();
        Long id = new TransactionTemplate(manager).execute(tx -> {
            Long result = invoker.invoke(insertUser(name));
            assertTrue(invoker.getExecutionHistory().isEmpty());
            return result;
        });
        try {
            assertEquals(1, invoker.getExecutionHistory().size());
            assertEquals(1, jdbc.queryForObject("select count(*) from users where id=?",Integer.class,id));
        } finally { jdbc.update("delete from users where id=?",id); }
    }

    @Test
    void rollbackDoesNotRecordSuccessfulExecute() {
        var invoker = new MatchCommandInvoker();
        String name = "command-"+java.util.UUID.randomUUID();
        new TransactionTemplate(manager).executeWithoutResult(tx -> {
            invoker.invoke(insertUser(name));
            tx.setRollbackOnly();
        });
        assertTrue(invoker.getExecutionHistory().isEmpty());
        assertEquals(0, jdbc.queryForObject("select count(*) from users where username=?",Integer.class,name));
    }

    @Test
    void failureBeforeCommitRollsBackDatabaseAndHistory() {
        var invoker = new MatchCommandInvoker();
        String name = "command-"+java.util.UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(manager).executeWithoutResult(tx -> {
            invoker.invoke(insertUser(name));
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                public void beforeCommit(boolean readOnly) { throw new IllegalStateException("forced commit failure"); }
            });
        }));
        assertTrue(invoker.getExecutionHistory().isEmpty());
        assertEquals(0, jdbc.queryForObject("select count(*) from users where username=?",Integer.class,name));
    }
}

