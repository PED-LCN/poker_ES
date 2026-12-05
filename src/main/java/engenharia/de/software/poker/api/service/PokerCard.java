package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.model.enums.Rank;
import engenharia.de.software.poker.api.model.enums.Suit;

public record PokerCard(Rank rank, Suit suit) { }
