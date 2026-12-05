package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.dto.match.ApiResponse;
import engenharia.de.software.poker.api.dto.match.CreateMatchRequest;
import engenharia.de.software.poker.api.dto.match.MatchEntryResponse;
import engenharia.de.software.poker.api.dto.match.MatchListResponse;
import engenharia.de.software.poker.api.exception.*;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import engenharia.de.software.poker.api.observer.InitialCardDistributionObserver;
import engenharia.de.software.poker.api.observer.MatchStartEventPublisher;
import engenharia.de.software.poker.api.observer.MatchStartSubject;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import engenharia.de.software.poker.api.repository.proxy.JpaAvailableMatchesProvider;
import engenharia.de.software.poker.api.repository.proxy.MatchRepositoryCacheProxy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Objects;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final AvailableMatchesProvider availableMatchesProvider;
    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final PokerRoundRepository pokerRoundRepository;
    private final MatchStartSubject matchStartSubject;

    public MatchService(MatchRepository matchRepository,
                        PlayerRepository playerRepository,
                        UserRepository userRepository,
                        CardDistributionService cardDistributionService,
                        PokerRoundRepository pokerRoundRepository) {
        this(matchRepository,
                new MatchRepositoryCacheProxy(new JpaAvailableMatchesProvider(matchRepository)),
                playerRepository,
                userRepository,
                pokerRoundRepository,
                new MatchStartEventPublisher(List.of(new InitialCardDistributionObserver(cardDistributionService))));
    }

    public MatchService(MatchRepository matchRepository,
                        AvailableMatchesProvider availableMatchesProvider,
                        PlayerRepository playerRepository,
                        UserRepository userRepository,
                        CardDistributionService cardDistributionService,
                        PokerRoundRepository pokerRoundRepository) {
        this(matchRepository,
                availableMatchesProvider,
                playerRepository,
                userRepository,
                pokerRoundRepository,
                new MatchStartEventPublisher(List.of(new InitialCardDistributionObserver(cardDistributionService))));
    }

    @Autowired
    public MatchService(MatchRepository matchRepository,
                        AvailableMatchesProvider availableMatchesProvider,
                        PlayerRepository playerRepository,
                        UserRepository userRepository,
                        PokerRoundRepository pokerRoundRepository,
                        MatchStartSubject matchStartSubject) {
        this.matchRepository = matchRepository;
        this.availableMatchesProvider = availableMatchesProvider;
        this.playerRepository = playerRepository;
        this.userRepository = userRepository;
        this.pokerRoundRepository = pokerRoundRepository;
        this.matchStartSubject = matchStartSubject;
    }

    @Transactional
    public MatchEntryResponse createMatch(CreateMatchRequest request) {
        if (request == null || request.userId() == null || request.minPlayersToStart() == null
                || request.maxPlayers() == null || request.minPlayersToStart() < 2
                || request.maxPlayers() < 2 || request.maxPlayers() > CardDistributionService.DEFAULT_MAX_PLAYERS
                || request.minPlayersToStart() > request.maxPlayers()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Player limits must be between 2 and 9, and minimum cannot exceed maximum.");
        }
        var user = userRepository.findById(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        PokerTable table = new PokerTable();
        table.setMinPlayersToStart(request.minPlayersToStart());
        table.setMaxPlayers(request.maxPlayers());
        Match match = new Match(null, MatchStatus.WAITING_PLAYERS, table, null);
        table.setMatch(match);
        match = matchRepository.save(match);
        Player creator = new Player();
        creator.setUser(user);
        creator.setMatch(match);
        creator = playerRepository.save(creator);
        table.addPlayer(creator);
        match.setCreator(creator);
        matchRepository.save(match);
        invalidateAvailableMatchesAfterCommit();
        return new MatchEntryResponse(true, "Match created successfully.", match.getId(), creator.getId());
    }

    @Transactional
    public MatchEntryResponse joinMatch(Long matchId, Long userId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found."));

        match.validateCanJoin();

        var user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        if (playerRepository.existsByMatchIdAndUserId(matchId, userId)) {
            throw new InvalidMatchStateException("User has already joined this match.");
        }

        PokerTable table = match.getPokerTable();

        if (!table.isAvailable()) {
            throw new TableFullException("Cannot join. The table is full.");
        }

        Player player = new Player();
        player.setUser(user);
        player.setMatch(match);
        player = playerRepository.save(player);
        table.addPlayer(player);
        matchRepository.save(match);
        invalidateAvailableMatchesAfterCommit();

        return new MatchEntryResponse(true, "Player successfully joined the match.", matchId, player.getId());
    }

    @Transactional
    public ApiResponse startMatch(Long matchId, Long requestingPlayerId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found."));

        match.validateCanStart();

        validateCreator(match, matchId, requestingPlayerId);

        PokerTable table = match.getPokerTable();

        if (table.getPlayers().size() < table.getMinPlayersToStart()) {
            throw new NotEnoughPlayersException("Not enough players to start the match.");
        }

        match.start();
        Match savedMatch = matchRepository.save(match);
        matchStartSubject.notifyMatchStarted(savedMatch);
        invalidateAvailableMatchesAfterCommit();
        return new ApiResponse(true, "Match started and cards distributed successfully.");
    }

    @Transactional
    public ApiResponse finishMatch(Long matchId, Long requestingPlayerId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found."));

        match.validateCanFinish();
        validateCreator(match, matchId, requestingPlayerId);
        if (!pokerRoundRepository.existsByMatchId(matchId)
                || pokerRoundRepository.existsByMatchIdAndStatusNot(matchId, RoundStatus.FINALIZADA)) {
            throw new InvalidMatchStateException("All match rounds must be finished before the match can finish.");
        }

        match.finish();
        matchRepository.save(match);
        invalidateAvailableMatchesAfterCommit();
        return new ApiResponse(true, "Match finished successfully.");
    }

    private void validateCreator(Match match, Long matchId, Long requestingPlayerId) {
        Player creator = match.getCreator();
        if (creator == null || !Objects.equals(creator.getId(), requestingPlayerId)
                || creator.getMatch() == null || !Objects.equals(creator.getMatch().getId(), matchId)) {
            throw new UnauthorizedActionException("Only the match creator can change the match state.");
        }
    }

    private void invalidateAvailableMatchesAfterCommit() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            availableMatchesProvider.invalidateCache();
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                availableMatchesProvider.invalidateCache();
            }
        });
    }

    @Transactional(readOnly = true)
    public List<MatchListResponse> listarPartidasDisponiveis() {
        List<Match> matches = availableMatchesProvider.findAvailableMatches(MatchStatus.WAITING_PLAYERS);
        return matches.stream()
                .map(MatchListResponse::fromEntity)
                .toList();
    }
}