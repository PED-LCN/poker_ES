package engenharia.de.software.poker.api.service;

import java.util.List;

public interface HandScoringStrategy {
    HandValue evaluate(List<PokerCard> sevenCards);
}
