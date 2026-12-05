package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.model.entity.PokerRound;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RoundScoringIntegrationTest {
    @Autowired RoundScoringService scoring;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;

    private long[] fixture() {
        String name = "strategy-" + UUID.randomUUID();
        Long user = jdbc.queryForObject("insert into users(username,email,senha,role) values (?,?,'test','USER') returning id", Long.class, name, name+"@test.invalid");
        Long match = jdbc.queryForObject("insert into matches(state) values ('IN_PROGRESS') returning id", Long.class);
        Long player = jdbc.queryForObject("insert into players(user_id,match_id) values (?,?) returning id", Long.class,user,match);
        jdbc.update("update matches set creator_id=? where id=?",player,match);
        Long round = jdbc.queryForObject("insert into poker_rounds(match_id,status,cards_dealt) values (?,'EM_ANDAMENTO',true) returning id",Long.class,match);
        jdbc.update("insert into round_participants(round_id,player_id,seat_order,eligible) values (?,?,1,true)",round,player);
        jdbc.update("insert into dealt_cards(round_id,player_id,suit,rank,deal_order) values (?,?,'PAUS','AS',1),(?,?,'OUROS','REI',2)",round,player,round,player);
        String[] ranks={"DOIS","QUATRO","SEIS","OITO","DEZ"};
        for(int i=0;i<5;i++) jdbc.update("insert into remaining_deck_cards(round_id,suit,rank,deck_position) values (?,'COPAS',?,?)",round,ranks[i],i+1);
        return new long[]{round,player};
    }

    @Test
    void persistsResultAndRejectsRepeatedFinalization() {
        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            long[] ids=fixture();
            var result=scoring.finishRound(ids[0],ids[1]);
            em.flush(); em.clear();
            PokerRound persisted=em.find(PokerRound.class,ids[0]);
            assertEquals(RoundStatus.FINALIZADA,persisted.getStatus());
            assertEquals(5,persisted.getCommunityCards().size());
            assertEquals(1,persisted.getWinners().size());
            assertEquals(result.points(),persisted.getWinningPoints());
            assertThrows(engenharia.de.software.poker.api.exception.InvalidMatchStateException.class,
                () -> scoring.finishRound(ids[0],ids[1]));
            tx.setRollbackOnly();
        });
    }

    @Test
    void concurrentFinalizationWaitsForCommitAndThenRejectsDuplicate() throws Exception {
        var template = new TransactionTemplate(transactionManager);
        long[] ids = template.execute(tx -> fixture());
        var entered = new java.util.concurrent.CountDownLatch(1);
        var release = new java.util.concurrent.CountDownLatch(1);
        var executor = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> template.execute(tx -> {
                scoring.finishRound(ids[0], ids[1]);
                entered.countDown();
                try { if (!release.await(10, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("timeout"); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                return true;
            }));
            assertTrue(entered.await(10, java.util.concurrent.TimeUnit.SECONDS));
            var started = new java.util.concurrent.CountDownLatch(1);
            var second = executor.submit(() -> {
                started.countDown();
                return template.execute(tx -> scoring.finishRound(ids[0], ids[1]));
            });
            assertTrue(started.await(5, java.util.concurrent.TimeUnit.SECONDS));
            assertThrows(java.util.concurrent.TimeoutException.class,
                () -> second.get(300, java.util.concurrent.TimeUnit.MILLISECONDS));
            release.countDown();
            assertTrue(first.get(10, java.util.concurrent.TimeUnit.SECONDS));
            var failure = assertThrows(java.util.concurrent.ExecutionException.class,
                () -> second.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertInstanceOf(engenharia.de.software.poker.api.exception.InvalidMatchStateException.class, failure.getCause());
            assertEquals(1, jdbc.queryForObject("select count(*) from round_winners where round_id=?",Integer.class,ids[0]));
        } finally {
            release.countDown();
            executor.shutdown();
            executor.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS);
            template.executeWithoutResult(tx -> {
                Long match=jdbc.queryForObject("select match_id from players where id=?",Long.class,ids[1]);
                Long user=jdbc.queryForObject("select user_id from players where id=?",Long.class,ids[1]);
                jdbc.update("delete from poker_rounds where id=?",ids[0]);
                jdbc.update("update matches set creator_id=null where id=?",match);
                jdbc.update("delete from players where id=?",ids[1]);
                jdbc.update("delete from matches where id=?",match);
                jdbc.update("delete from users where id=?",user);
            });
        }
    }

    @Test
    void rollbackDiscardsScoringWrites() {
        Long before=jdbc.queryForObject("select count(*) from round_winners",Long.class);
        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            long[] ids=fixture();
            scoring.finishRound(ids[0],ids[1]);
            em.flush();
            assertEquals(1,jdbc.queryForObject("select count(*) from round_winners where round_id=?",Integer.class,ids[0]));
            tx.setRollbackOnly();
        });
        assertEquals(before,jdbc.queryForObject("select count(*) from round_winners",Long.class));
    }
}
