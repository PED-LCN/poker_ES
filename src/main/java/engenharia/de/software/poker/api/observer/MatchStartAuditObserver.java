package engenharia.de.software.poker.api.observer;

import engenharia.de.software.poker.api.model.entity.Match;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class MatchStartAuditObserver implements MatchStartObserver {

    @Override
    public void onMatchStarted(Match match) {
        int playersCount = (match.getPokerTable() != null && match.getPokerTable().getPlayers() != null)
                ? match.getPokerTable().getPlayers().size()
                : 0;
        log.info("Partida {} iniciada com {} jogadores na mesa.", match.getId(), playersCount);
    }
}