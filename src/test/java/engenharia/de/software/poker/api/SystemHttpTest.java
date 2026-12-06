package engenharia.de.software.poker.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SystemHttpTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    private RestClient client;
    private int checks;
    private Map call(String method,String path,Object body,int expected) {
        var request=client.method(org.springframework.http.HttpMethod.valueOf(method)).uri(path);
        if(body!=null) request.contentType(org.springframework.http.MediaType.APPLICATION_JSON).body(body);
        try {
            var response=request.retrieve().toEntity(Object.class);
            assertEquals(expected,response.getStatusCode().value(),path);
            checks++;
            if(response.getBody() instanceof Map m) return m;
            return Map.of("list",response.getBody());
        } catch(RestClientResponseException ex) {
            assertEquals(expected,ex.getStatusCode().value(),path+" "+ex.getResponseBodyAsString());
            checks++;
            return Map.of();
        }
    }
    private boolean listed(long match) {
        var list=(List<Map>)call("GET","/poker/partidasAbertas",null,200).get("list");
        return list.stream().anyMatch(m -> ((Number)m.get("matchId")).longValue()==match);
    }
    @Test
    void fullHttpLifecycleAndInvalidActions() {
        client=RestClient.create("http://localhost:"+port);
        String prefix="system"+UUID.randomUUID().toString().replace("-","");
        Long match=null;
        try {
            call("POST","/poker/cadastro",Map.of("username","x","email","invalid","password","a"),400);
            var first=call("POST","/poker/cadastro",Map.of("username",prefix+"a","email",prefix+"a@test.invalid","password","Testing123!"),201);
            var second=call("POST","/poker/cadastro",Map.of("username",prefix+"b","email",prefix+"b@test.invalid","password","Testing123!"),201);
            long user=((Number)first.get("id")).longValue(), guest=((Number)second.get("id")).longValue();
            call("POST","/poker/partidas",Map.of("userId",user,"minPlayersToStart",3,"maxPlayers",2),400);
            call("POST","/poker/partidas",Map.of("userId",Long.MAX_VALUE,"minPlayersToStart",2,"maxPlayers",2),404);
            var created=call("POST","/poker/partidas",Map.of("userId",user,"minPlayersToStart",2,"maxPlayers",2),201);
            match=((Number)created.get("matchId")).longValue();
            long creator=((Number)created.get("playerId")).longValue();
            assertTrue(listed(match));
            call("POST","/poker/"+match+"/iniciar?idJogador="+creator,null,422);
            call("POST","/poker/"+match+"/entrar?idUsuario="+user,null,409);
            var joined=call("POST","/poker/"+match+"/entrar?idUsuario="+guest,null,200);
            long player=((Number)joined.get("playerId")).longValue();
            assertFalse(listed(match));
            call("POST","/poker/"+match+"/iniciar?idJogador="+player,null,403);
            var started=call("POST","/poker/"+match+"/iniciar?idJogador="+creator,null,200);
            assertNotNull(started.get("roundId"));
            Long round=((Number)started.get("roundId")).longValue();
            assertEquals(4,jdbc.queryForObject("select count(*) from dealt_cards where round_id=?",Integer.class,round));
            assertEquals(48,jdbc.queryForObject("select count(*) from remaining_deck_cards where round_id=?",Integer.class,round));
            call("GET","/poker/rodadas/"+round+"/jogadores/"+creator+"/cartas",null,200);
            call("POST","/poker/rodadas/"+round+"/distribuir",null,409);
            call("POST","/poker/"+match+"/finalizar?idJogador="+creator,null,409);
            call("POST","/poker/rodadas/"+round+"/finalizar?idJogador="+player,null,403);
            var result=call("POST","/poker/rodadas/"+round+"/finalizar?idJogador="+creator,null,200);
            assertFalse(((List)result.get("winnerPlayerIds")).isEmpty());
            assertEquals(5,((List)result.get("communityCards")).size());
            call("POST","/poker/rodadas/"+round+"/concluir?idJogador="+creator,null,409);
            call("POST","/poker/"+match+"/finalizar?idJogador="+creator,null,200);
            call("POST","/poker/"+match+"/finalizar?idJogador="+creator,null,409);
            assertFalse(listed(match));
            System.out.println("HTTP system checks passed: "+checks);
        } finally {
            if(match!=null) {
                Long table=jdbc.queryForObject("select table_id from matches where id=?",Long.class,match);
                jdbc.update("delete from poker_rounds where match_id=?",match);
                jdbc.update("delete from table_players where table_id=?",table);
                jdbc.update("update matches set creator_id=null where id=?",match);
                jdbc.update("delete from players where match_id=?",match);
                jdbc.update("delete from matches where id=?",match);
                jdbc.update("delete from poker_tables where id=?",table);
            }
            jdbc.update("delete from users where username like ?",prefix+"%");
        }
    }
}

