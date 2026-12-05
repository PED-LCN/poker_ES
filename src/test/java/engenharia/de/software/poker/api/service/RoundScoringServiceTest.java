package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.model.entity.*;
import engenharia.de.software.poker.api.model.enums.Rank;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import engenharia.de.software.poker.api.model.enums.Suit;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoundScoringServiceTest {
    @Mock PokerRoundRepository roundRepository;
    private RoundScoringService scoringService;

    @BeforeEach
    void setUp() {
        scoringService = new RoundScoringService(roundRepository, new TexasHoldemScoringStrategy());
    }

    @Test
    void finalizesRoundAndPersistsWinnerAndBoard() {
        PokerRound round = roundWithTwoPlayers();
        when(roundRepository.findForUpdateById(12L)).thenReturn(Optional.of(round));
        when(roundRepository.save(round)).thenReturn(round);

        var result = scoringService.finishRound(12L, 1L);

        assertEquals(List.of(1L), result.winnerPlayerIds());
        assertEquals("FINALIZADA", result.status());
        assertEquals(5, round.getCommunityCards().size());
        assertEquals(1, round.getWinners().size());
        assertNotNull(round.getWinningPoints());
        verify(roundRepository).save(round);
    }

    @Test
    void cannotFinalizeRoundTwice() {
        PokerRound round = roundWithTwoPlayers();
        round.setStatus(RoundStatus.FINALIZADA);
        when(roundRepository.findForUpdateById(12L)).thenReturn(Optional.of(round));

        assertThrows(InvalidMatchStateException.class, () -> scoringService.finishRound(12L, 1L));
        verify(roundRepository, never()).save(any());
    }

    @Test
    void rejectsFinalizationWhenTheDeckHasFewerThanFiveCards() {
        PokerRound round = roundWithTwoPlayers();
        round.getRemainingDeck().clear();
        when(roundRepository.findForUpdateById(12L)).thenReturn(Optional.of(round));

        assertThrows(InvalidMatchStateException.class, () -> scoringService.finishRound(12L, 1L));
        verify(roundRepository, never()).save(any());
    }

    @Test
    void returnsEveryWinnerWhenTheBestHandIsOnTheBoard() {
        PokerRound round = roundWithTwoPlayers();
        round.getRemainingDeck().clear();
        addRemainingCard(round, Rank.DEZ, Suit.COPAS, 1);
        addRemainingCard(round, Rank.VALETE, Suit.COPAS, 2);
        addRemainingCard(round, Rank.DAMA, Suit.COPAS, 3);
        addRemainingCard(round, Rank.REI, Suit.COPAS, 4);
        addRemainingCard(round, Rank.AS, Suit.COPAS, 5);
        when(roundRepository.findForUpdateById(12L)).thenReturn(Optional.of(round));
        when(roundRepository.save(round)).thenReturn(round);

        var result = scoringService.finishRound(12L, 1L);

        assertEquals(List.of(1L, 2L), result.winnerPlayerIds());
    }

    @Test
    void rejectsNonCreatorWithoutSaving() {
        PokerRound round = roundWithTwoPlayers();
        when(roundRepository.findForUpdateById(12L)).thenReturn(Optional.of(round));
        assertThrows(engenharia.de.software.poker.api.exception.UnauthorizedActionException.class,
                () -> scoringService.finishRound(12L, 2L));
        verify(roundRepository, never()).save(any());
    }

    private PokerRound roundWithTwoPlayers() {
        PokerRound round = PokerRound.builder().id(12L).status(RoundStatus.EM_ANDAMENTO)
                .participants(new ArrayList<>()).dealtCards(new ArrayList<>()).remainingDeck(new ArrayList<>())
                .communityCards(new ArrayList<>()).winners(new ArrayList<>()).build();
        Player first = new Player(1L);
        Player second = new Player(2L);
        Match match = new Match(3L, MatchStatus.IN_PROGRESS, null, first);
        first.setMatch(match);
        round.setMatch(match);
        round.setCardsDealt(true);
        round.getParticipants().add(RoundParticipant.builder().round(round).player(first).seatOrder(1).eligible(true).build());
        round.getParticipants().add(RoundParticipant.builder().round(round).player(second).seatOrder(2).eligible(true).build());
        addHoleCard(round, first, Rank.AS, Suit.PAUS, 1);
        addHoleCard(round, first, Rank.REI, Suit.OUROS, 2);
        addHoleCard(round, second, Rank.VALETE, Suit.PAUS, 3);
        addHoleCard(round, second, Rank.NOVE, Suit.COPAS, 4);
        addRemainingCard(round, Rank.DOIS, Suit.PAUS, 1);
        addRemainingCard(round, Rank.QUATRO, Suit.OUROS, 2);
        addRemainingCard(round, Rank.SEIS, Suit.PAUS, 3);
        addRemainingCard(round, Rank.OITO, Suit.OUROS, 4);
        addRemainingCard(round, Rank.DEZ, Suit.PAUS, 5);
        return round;
    }

    private void addHoleCard(PokerRound round, Player player, Rank rank, Suit suit, int order) {
        round.getDealtCards().add(DealtCard.builder().round(round).player(player).rank(rank).suit(suit).dealOrder(order).build());
    }

    private void addRemainingCard(PokerRound round, Rank rank, Suit suit, int position) {
        round.getRemainingDeck().add(RemainingDeckCard.builder().round(round).rank(rank).suit(suit).deckPosition(position).build());
    }
}
