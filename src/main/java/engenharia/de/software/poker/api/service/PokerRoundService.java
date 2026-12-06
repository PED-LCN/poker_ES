package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.dto.match.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PokerRoundService {
    private final RoundScoringService scoringService;

    public ApiResponse finishRound(Long roundId, Long requestingPlayerId) {
        scoringService.finishRound(roundId, requestingPlayerId);
        return new ApiResponse(true, "Round finished successfully.");
    }
}
