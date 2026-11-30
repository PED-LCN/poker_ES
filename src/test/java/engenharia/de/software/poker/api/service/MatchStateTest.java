package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.MatchAlreadyStartedException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MatchStateTest {

    @Test
    void newMatchStartsWaitingForPlayers() {
        assertEquals(MatchStatus.WAITING_PLAYERS, new Match().getState());
    }

    @Test
    void waitingMatchAllowsJoiningAndCanStart() {
        Match match = matchIn(MatchStatus.WAITING_PLAYERS);

        assertDoesNotThrow(match::validateCanJoin);
        assertDoesNotThrow(match::validateCanStart);
        match.start();

        assertEquals(MatchStatus.IN_PROGRESS, match.getState());
    }

    @Test
    void inProgressMatchCannotBeJoinedOrStartedAgainAndCanFinish() {
        Match match = matchIn(MatchStatus.IN_PROGRESS);

        assertThrows(MatchAlreadyStartedException.class, match::validateCanJoin);
        assertThrows(InvalidMatchStateException.class, match::validateCanStart);
        assertThrows(InvalidMatchStateException.class, match::start);
        match.finish();

        assertEquals(MatchStatus.FINISHED, match.getState());
    }

    @Test
    void finishedMatchRejectsAllFurtherActions() {
        Match match = matchIn(MatchStatus.FINISHED);

        assertThrows(MatchAlreadyStartedException.class, match::validateCanJoin);
        assertThrows(InvalidMatchStateException.class, match::validateCanStart);
        assertThrows(InvalidMatchStateException.class, match::start);
        assertThrows(InvalidMatchStateException.class, match::finish);
    }

    @Test
    void waitingMatchCannotFinish() {
        Match match = matchIn(MatchStatus.WAITING_PLAYERS);

        assertThrows(InvalidMatchStateException.class, match::finish);
        assertEquals(MatchStatus.WAITING_PLAYERS, match.getState());
    }

    private Match matchIn(MatchStatus status) {
        return new Match(null, status, null, null);
    }
}
