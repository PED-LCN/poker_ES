package engenharia.de.software.poker.api.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PokerRoundServiceTest {
    @Test
    void legacyConclusionUsesScoringAndPreservesResponse() {
        RoundScoringService scoring = mock(RoundScoringService.class);
        var result = new PokerRoundService(scoring).finishRound(7L, 10L);
        assertTrue(result.success());
        verify(scoring).finishRound(7L, 10L);
    }
    @Test
    void legacyConclusionPropagatesFailure() {
        RoundScoringService scoring = mock(RoundScoringService.class);
        doThrow(new IllegalStateException("failure")).when(scoring).finishRound(7L, 10L);
        assertThrows(IllegalStateException.class, () -> new PokerRoundService(scoring).finishRound(7L, 10L));
    }
}
