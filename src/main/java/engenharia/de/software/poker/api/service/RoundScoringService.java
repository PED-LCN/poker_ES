package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.dto.card.CardResponse;
import engenharia.de.software.poker.api.dto.card.RoundResultResponse;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.model.entity.*;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class RoundScoringService {
    private final PokerRoundRepository roundRepository;
    private final HandScoringStrategy scoringStrategy;

    @Transactional
    public RoundResultResponse finishRound(Long roundId, Long requestingPlayerId) {
        PokerRound round = roundRepository.findForUpdateById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found."));
        Match match = round.getMatch();
        if (match == null || match.getCreator() == null
                || !Objects.equals(match.getCreator().getId(), requestingPlayerId)
                || match.getCreator().getMatch() == null
                || !Objects.equals(match.getCreator().getMatch().getId(), match.getId())) {
            throw new engenharia.de.software.poker.api.exception.UnauthorizedActionException(
                    "Only the match creator can finish a round.");
        }
        if (!round.isCardsDealt() || round.getStatus() != RoundStatus.EM_ANDAMENTO || !round.getCommunityCards().isEmpty()) {
            throw new InvalidMatchStateException("Only a round in progress without a board can be finalized.");
        }
        List<RoundParticipant> participants = round.getParticipants().stream()
                .filter(RoundParticipant::isEligible).toList();
        if (participants.isEmpty()) throw new InvalidMatchStateException("The round has no eligible players.");
        List<RemainingDeckCard> boardCards = round.getRemainingDeck().stream()
                .sorted(Comparator.comparingInt(RemainingDeckCard::getDeckPosition)).limit(5).toList();
        if (boardCards.size() != 5) throw new InvalidMatchStateException("The remaining deck does not contain five community cards.");

        Set<PokerCard> usedCards = new HashSet<>();
        for (DealtCard dealtCard : round.getDealtCards()) {
            PokerCard card = new PokerCard(dealtCard.getRank(), dealtCard.getSuit());
            if (!usedCards.add(card)) throw new InvalidMatchStateException("The round contains duplicate cards.");
        }
        List<PokerCard> board = boardCards.stream().map(card -> new PokerCard(card.getRank(), card.getSuit())).toList();
        for (PokerCard card : board) {
            if (!usedCards.add(card)) throw new InvalidMatchStateException("The remaining deck contains a card already dealt to a player.");
        }

        List<HandValue> scores = new ArrayList<>();
        for (RoundParticipant participant : participants) {
            List<DealtCard> holeCards = round.getDealtCards().stream()
                    .filter(card -> Objects.equals(card.getPlayer().getId(), participant.getPlayer().getId())).toList();
            if (holeCards.size() != 2) throw new InvalidMatchStateException("Each eligible player must have exactly two hole cards.");
            List<PokerCard> sevenCards = new ArrayList<>(board);
            holeCards.stream().map(card -> new PokerCard(card.getRank(), card.getSuit())).forEach(sevenCards::add);
            scores.add(scoringStrategy.evaluate(sevenCards));
        }

        HandValue winningValue = scores.stream().max(HandValue::compareTo).orElseThrow();
        for (int i = 0; i < participants.size(); i++) {
            if (scores.get(i).compareTo(winningValue) == 0) {
                round.getWinners().add(RoundWinner.builder().round(round).player(participants.get(i).getPlayer()).build());
            }
        }
        round.getRemainingDeck().removeAll(boardCards);
        for (int i = 0; i < boardCards.size(); i++) {
            RemainingDeckCard card = boardCards.get(i);
            round.getCommunityCards().add(CommunityCard.builder().round(round).rank(card.getRank()).suit(card.getSuit()).boardOrder(i + 1).build());
        }
        round.setWinningHandCategory(winningValue.category());
        round.setWinningPoints(winningValue.points());
        round.setStatus(RoundStatus.FINALIZADA);

        PokerRound saved = roundRepository.save(round);
        List<Long> winnerIds = saved.getWinners().stream().map(winner -> winner.getPlayer().getId()).toList();
        List<CardResponse> community = saved.getCommunityCards().stream()
                .map(card -> new CardResponse(card.getRank(), card.getSuit(), card.getBoardOrder())).toList();
        return new RoundResultResponse(saved.getId(), winnerIds, saved.getWinningHandCategory(),
                saved.getWinningPoints(), saved.getStatus().name(), community);
    }
}
