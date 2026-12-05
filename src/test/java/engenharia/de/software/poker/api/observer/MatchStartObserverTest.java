package engenharia.de.software.poker.api.observer;

import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import engenharia.de.software.poker.api.service.CardDistributionService;
import engenharia.de.software.poker.api.service.MatchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchStartObserverTest {

    @Mock private MatchRepository matchRepository;
    @Mock private AvailableMatchesProvider availableMatchesProvider;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private PokerRoundRepository pokerRoundRepository;
    @Mock private CardDistributionService cardDistributionService;

    private Match match;

    @BeforeEach
    void setUp() {
        PokerTable table = new PokerTable();
        Player creator = new Player(10L);
        match = new Match(3L, MatchStatus.WAITING_PLAYERS, table, creator);
        creator.setMatch(match);
        table.getPlayers().add(creator);
        table.getPlayers().add(new Player(11L));
    }

    @Test
    void deveNotificarTodosObservadoresRegistradosEIgnorarAposDetach() {
        MatchStartEventPublisher publisher = new MatchStartEventPublisher();
        MatchStartObserver observer1 = mock(MatchStartObserver.class);
        MatchStartObserver observer2 = mock(MatchStartObserver.class);

        publisher.attach(observer1);
        publisher.attach(observer1);
        publisher.attach(observer2);

        publisher.notifyMatchStarted(match);

        verify(observer1, times(1)).onMatchStarted(match);
        verify(observer2, times(1)).onMatchStarted(match);

        publisher.detach(observer2);
        publisher.notifyMatchStarted(match);

        verify(observer1, times(2)).onMatchStarted(match);
        verify(observer2, times(1)).onMatchStarted(match);
    }

    @Test
    void initialCardDistributionObserverDeveAcionarDistribuicaoDaUS13() {
        InitialCardDistributionObserver observer = new InitialCardDistributionObserver(cardDistributionService);

        observer.onMatchStarted(match);

        verify(cardDistributionService, times(1)).createAndDistributeInitialRound(match);
    }

    @Test
    void matchStartAuditObserverNaoDeveLancarExcecaoComOuSemMesa() {
        MatchStartAuditObserver auditObserver = new MatchStartAuditObserver();

        assertDoesNotThrow(() -> auditObserver.onMatchStarted(match));

        Match matchWithoutTable = new Match(4L, MatchStatus.IN_PROGRESS, null, null);
        assertDoesNotThrow(() -> auditObserver.onMatchStarted(matchWithoutTable));
    }

    @Test
    void matchServiceDeveNotificarSubjectAoIniciarPartida() {
        MatchStartEventPublisher publisher = new MatchStartEventPublisher(
                List.of(new InitialCardDistributionObserver(cardDistributionService), new MatchStartAuditObserver())
        );
        MatchService service = new MatchService(
                matchRepository, availableMatchesProvider, playerRepository,
                userRepository, pokerRoundRepository, publisher
        );

        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));
        when(matchRepository.save(match)).thenReturn(match);

        var response = service.startMatch(3L, 10L);

        assertTrue(response.success());
        assertEquals(MatchStatus.IN_PROGRESS, match.getState());
        verify(cardDistributionService, times(1)).createAndDistributeInitialRound(match);
    }

    @Test
    void matchServiceNaoDeveNotificarSubjectQuandoInicioForNaoAutorizado() {
        MatchStartSubject subject = mock(MatchStartSubject.class);
        MatchService service = new MatchService(
                matchRepository, availableMatchesProvider, playerRepository,
                userRepository, pokerRoundRepository, subject
        );

        when(matchRepository.findById(3L)).thenReturn(Optional.of(match));

        assertThrows(UnauthorizedActionException.class, () -> service.startMatch(3L, 99L));

        verify(subject, never()).notifyMatchStarted(any());
        verifyNoInteractions(cardDistributionService);
    }
}