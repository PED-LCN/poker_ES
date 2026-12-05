package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.dto.match.MatchListResponse;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import engenharia.de.software.poker.api.repository.proxy.MatchRepositoryCacheProxy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchServiceListarPartidasDisponiveisTest {

    @Mock
    private MatchRepository matchRepository;

    @Mock
    private MatchRepositoryCacheProxy matchRepositoryCacheProxy;

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CardDistributionService cardDistributionService;

    @Mock
    private PokerRoundRepository pokerRoundRepository;

    private MatchService matchService;

    @BeforeEach
    void setUp() {
        matchService = new MatchService(
                matchRepository,
                matchRepositoryCacheProxy,
                playerRepository,
                userRepository,
                cardDistributionService,
                pokerRoundRepository
        );
    }

    @Test
    void deveRetornarListaMapeadaDePartidasDisponiveisViaProxy() {
        Match partida1 = mock(Match.class);
        Match partida2 = mock(Match.class);

        when(matchRepositoryCacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS))
                .thenReturn(List.of(partida1, partida2));

        try (var mockedStatic = mockStatic(MatchListResponse.class)) {
            MatchListResponse dto1 = mock(MatchListResponse.class);
            MatchListResponse dto2 = mock(MatchListResponse.class);
            mockedStatic.when(() -> MatchListResponse.fromEntity(partida1)).thenReturn(dto1);
            mockedStatic.when(() -> MatchListResponse.fromEntity(partida2)).thenReturn(dto2);

            List<MatchListResponse> resultado = matchService.listarPartidasDisponiveis();

            assertEquals(2, resultado.size());
            assertEquals(List.of(dto1, dto2), resultado);
            verify(matchRepositoryCacheProxy, times(1)).findAvailableMatches(MatchStatus.WAITING_PLAYERS);
            verifyNoInteractions(matchRepository);
        }
    }

    @Test
    void deveRetornarListaVaziaQuandoNaoHouverPartidasDisponiveis() {
        when(matchRepositoryCacheProxy.findAvailableMatches(MatchStatus.WAITING_PLAYERS))
                .thenReturn(List.of());

        List<MatchListResponse> resultado = matchService.listarPartidasDisponiveis();

        assertTrue(resultado.isEmpty());
        verify(matchRepositoryCacheProxy, times(1)).findAvailableMatches(MatchStatus.WAITING_PLAYERS);
    }
}