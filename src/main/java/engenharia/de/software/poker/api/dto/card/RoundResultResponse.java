package engenharia.de.software.poker.api.dto.card;

import engenharia.de.software.poker.api.model.enums.HandCategory;

import java.util.List;

public record RoundResultResponse(Long roundId, List<Long> winnerPlayerIds, HandCategory winningHand,
                                  long points, String status, List<CardResponse> communityCards) { }
