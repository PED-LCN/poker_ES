package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.model.enums.HandCategory;
import engenharia.de.software.poker.api.model.enums.Rank;
import engenharia.de.software.poker.api.model.enums.Suit;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TexasHoldemScoringStrategyTest {
    private final TexasHoldemScoringStrategy strategy = new TexasHoldemScoringStrategy();

    @Test
    void identifiesAllTenPokerHandCategories() {
        assertCategory(HandCategory.HIGH_CARD, cards("DOIS_PAUS QUATRO_OUROS SEIS_PAUS OITO_OUROS DEZ_PAUS VALETE_COPAS DAMA_OUROS"));
        assertCategory(HandCategory.ONE_PAIR, cards("OITO_PAUS OITO_OUROS DAMA_PAUS NOVE_OUROS SEIS_PAUS TRES_COPAS QUATRO_OUROS"));
        assertCategory(HandCategory.TWO_PAIR, cards("OITO_PAUS OITO_OUROS QUATRO_PAUS QUATRO_OUROS AS_PAUS DOIS_COPAS TRES_OUROS"));
        assertCategory(HandCategory.THREE_OF_A_KIND, cards("NOVE_PAUS NOVE_OUROS NOVE_COPAS REI_PAUS SETE_OUROS DOIS_COPAS QUATRO_PAUS"));
        assertCategory(HandCategory.STRAIGHT, cards("CINCO_PAUS SEIS_OUROS SETE_PAUS OITO_OUROS NOVE_COPAS DOIS_PAUS REI_OUROS"));
        assertCategory(HandCategory.FLUSH, cards("DOIS_COPAS QUATRO_COPAS SEIS_COPAS OITO_COPAS DEZ_COPAS TRES_PAUS CINCO_OUROS"));
        assertCategory(HandCategory.FULL_HOUSE, cards("OITO_PAUS OITO_OUROS OITO_COPAS TRES_PAUS TRES_OUROS DOIS_COPAS QUATRO_PAUS"));
        assertCategory(HandCategory.FOUR_OF_A_KIND, cards("SETE_PAUS SETE_OUROS SETE_COPAS SETE_ESPADAS REI_PAUS DOIS_OUROS TRES_COPAS"));
        assertCategory(HandCategory.STRAIGHT_FLUSH, cards("CINCO_COPAS SEIS_COPAS SETE_COPAS OITO_COPAS NOVE_COPAS DOIS_PAUS TRES_OUROS"));
        assertCategory(HandCategory.ROYAL_FLUSH, cards("DEZ_COPAS VALETE_COPAS DAMA_COPAS REI_COPAS AS_COPAS DOIS_PAUS TRES_OUROS"));
    }

    @Test
    void wheelStraightRanksFiveHigh() {
        HandValue wheel = strategy.evaluate(cards("AS_PAUS DOIS_OUROS TRES_PAUS QUATRO_OUROS CINCO_COPAS REI_PAUS DAMA_OUROS"));
        HandValue sixHigh = strategy.evaluate(cards("DOIS_PAUS TRES_OUROS QUATRO_PAUS CINCO_OUROS SEIS_COPAS REI_PAUS DAMA_OUROS"));

        assertEquals(HandCategory.STRAIGHT, wheel.category());
        org.junit.jupiter.api.Assertions.assertTrue(sixHigh.compareTo(wheel) > 0);
    }

    @Test
    void requiresSevenDistinctCards() {
        assertThrows(IllegalArgumentException.class, () -> strategy.evaluate(cards("AS_PAUS AS_PAUS TRES_PAUS QUATRO_OUROS CINCO_COPAS REI_PAUS DAMA_OUROS")));
    }

    @Test
    void pairTieUsesHighestKicker() {
        var ace = strategy.evaluate(cards("OITO_PAUS OITO_OUROS AS_PAUS NOVE_OUROS SEIS_PAUS TRES_COPAS QUATRO_OUROS"));
        var king = strategy.evaluate(cards("OITO_PAUS OITO_OUROS REI_PAUS NOVE_OUROS SEIS_PAUS TRES_COPAS QUATRO_OUROS"));
        org.junit.jupiter.api.Assertions.assertTrue(ace.compareTo(king) > 0);
        org.junit.jupiter.api.Assertions.assertTrue(ace.points() > king.points());
    }

    private void assertCategory(HandCategory expected, List<PokerCard> cards) {
        assertEquals(expected, strategy.evaluate(cards).category());
    }

    private List<PokerCard> cards(String encoded) {
        return java.util.Arrays.stream(encoded.split(" ")).map(value -> {
            String[] parts = value.split("_");
            return new PokerCard(Rank.valueOf(parts[0]), Suit.valueOf(parts[1]));
        }).toList();
    }
}
