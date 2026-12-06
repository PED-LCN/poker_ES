package engenharia.de.software.poker.api.observer;

import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.service.CardDistributionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InitialCardDistributionObserver implements MatchStartObserver {

    private final CardDistributionService cardDistributionService;

    @Override
    public void onMatchStarted(Match match) {
        cardDistributionService.createAndDistributeInitialRound(match);
    }
}