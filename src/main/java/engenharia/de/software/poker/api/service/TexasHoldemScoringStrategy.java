package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.model.enums.HandCategory;

import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class TexasHoldemScoringStrategy implements HandScoringStrategy {
    @Override
    public HandValue evaluate(List<PokerCard> sevenCards) {
        if (sevenCards == null || sevenCards.size() != 7 || new HashSet<>(sevenCards).size() != 7) {
            throw new IllegalArgumentException("Texas Hold'em evaluation requires seven distinct cards.");
        }
        HandValue best = null;
        for (int a = 0; a < 3; a++) for (int b = a + 1; b < 4; b++)
            for (int c = b + 1; c < 5; c++) for (int d = c + 1; d < 6; d++)
                for (int e = d + 1; e < 7; e++) {
                    HandValue value = evaluateFive(List.of(sevenCards.get(a), sevenCards.get(b), sevenCards.get(c),
                            sevenCards.get(d), sevenCards.get(e)));
                    if (best == null || value.compareTo(best) > 0) best = value;
                }
        return best;
    }

    private HandValue evaluateFive(List<PokerCard> cards) {
        List<Integer> ranks = cards.stream().map(card -> card.rank().ordinal() + 2).sorted(Comparator.reverseOrder()).toList();
        Map<Integer, Long> counts = ranks.stream().collect(Collectors.groupingBy(r -> r, Collectors.counting()));
        List<Map.Entry<Integer, Long>> groups = counts.entrySet().stream()
                .sorted(Map.Entry.<Integer, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey(Comparator.reverseOrder())))
                .toList();
        boolean flush = cards.stream().map(PokerCard::suit).distinct().count() == 1;
        int straightHigh = straightHigh(counts.keySet());
        if (flush && straightHigh == 14) return value(HandCategory.ROYAL_FLUSH, 14);
        if (flush && straightHigh > 0) return value(HandCategory.STRAIGHT_FLUSH, straightHigh);
        if (groups.get(0).getValue() == 4) return value(HandCategory.FOUR_OF_A_KIND, groups.get(0).getKey(), groups.get(1).getKey());
        if (groups.get(0).getValue() == 3 && groups.get(1).getValue() == 2)
            return value(HandCategory.FULL_HOUSE, groups.get(0).getKey(), groups.get(1).getKey());
        if (flush) return new HandValue(HandCategory.FLUSH, ranks);
        if (straightHigh > 0) return value(HandCategory.STRAIGHT, straightHigh);
        if (groups.get(0).getValue() == 3) {
            List<Integer> kickers = groups.subList(1, groups.size()).stream().map(Map.Entry::getKey).sorted(Comparator.reverseOrder()).toList();
            return value(HandCategory.THREE_OF_A_KIND, prepend(groups.get(0).getKey(), kickers));
        }
        List<Integer> pairs = groups.stream().filter(g -> g.getValue() == 2).map(Map.Entry::getKey).sorted(Comparator.reverseOrder()).toList();
        if (pairs.size() == 2) return value(HandCategory.TWO_PAIR, pairs.get(0), pairs.get(1),
                groups.stream().filter(g -> g.getValue() == 1).findFirst().orElseThrow().getKey());
        if (pairs.size() == 1) {
            List<Integer> kickers = groups.stream().filter(g -> g.getValue() == 1).map(Map.Entry::getKey).sorted(Comparator.reverseOrder()).toList();
            return value(HandCategory.ONE_PAIR, prepend(pairs.get(0), kickers));
        }
        return new HandValue(HandCategory.HIGH_CARD, ranks);
    }

    private int straightHigh(Set<Integer> ranks) {
        if (ranks.size() != 5) return 0;
        List<Integer> ascending = ranks.stream().sorted().toList();
        if (ascending.get(4) - ascending.get(0) == 4) return ascending.get(4);
        return ascending.equals(List.of(2, 3, 4, 5, 14)) ? 5 : 0;
    }

    private List<Integer> prepend(int value, List<Integer> rest) {
        List<Integer> result = new ArrayList<>(); result.add(value); result.addAll(rest); return result;
    }

    private HandValue value(HandCategory category, Integer... values) {
        return new HandValue(category, List.of(values));
    }

    private HandValue value(HandCategory category, List<Integer> values) {
        return new HandValue(category, values);
    }
}
