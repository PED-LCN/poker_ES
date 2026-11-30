package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.dto.match.ApiResponse;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.model.entity.PokerRound;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PokerRoundService {
    private final PokerRoundRepository roundRepository;

    @Transactional
    public ApiResponse finishRound(Long roundId, Long requestingPlayerId) {
        PokerRound round = roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found."));
        if (round.getStatus() != RoundStatus.EM_ANDAMENTO || !round.isCardsDealt()) {
            throw new InvalidMatchStateException("Only a round with dealt cards can be finished.");
        }
if (round.getMatch() == null || round.getMatch().getCreator() == null
                || !Objects.equals(round.getMatch().getCreator().getId(), requestingPlayerId)
                || round.getMatch().getCreator().getMatch() == null
                || !Objects.equals(round.getMatch().getCreator().getMatch().getId(), round.getMatch().getId())) {
            throw new UnauthorizedActionException("Only the match creator can finish a round.");
        }

        round.setStatus(RoundStatus.FINALIZADA);
        roundRepository.save(round);
        return new ApiResponse(true, "Round finished successfully.");
    }
}
