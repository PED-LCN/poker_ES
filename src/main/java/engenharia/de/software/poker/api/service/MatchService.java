package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.dto.match.ApiResponse;
import engenharia.de.software.poker.api.dto.match.MatchEntryResponse;
import engenharia.de.software.poker.api.dto.match.MatchListResponse;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.PokerRoundRepository;
import engenharia.de.software.poker.api.repository.UserRepository;
import engenharia.de.software.poker.api.repository.proxy.AvailableMatchesProvider;
import engenharia.de.software.poker.api.repository.proxy.JpaAvailableMatchesProvider;
import engenharia.de.software.poker.api.repository.proxy.MatchRepositoryCacheProxy;
import engenharia.de.software.poker.api.service.command.JoinMatchCommand;
import engenharia.de.software.poker.api.service.command.MatchCommand;
import engenharia.de.software.poker.api.service.command.MatchCommandInvoker;
import engenharia.de.software.poker.api.service.command.StartMatchCommand;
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
    private final CardDistributionService cardDistributionService;
    private final PokerRoundRepository pokerRoundRepository;
    private final MatchCommandInvoker commandInvoker;

    public MatchService(MatchRepository matchRepository,
                        PlayerRepository playerRepository,
                        UserRepository userRepository,
                        CardDistributionService cardDistributionService,
                        PokerRoundRepository pokerRoundRepository) {
        this(matchRepository,
                new MatchRepositoryCacheProxy(new JpaAvailableMatchesProvider(matchRepository)),
                playerRepository,
                userRepository,
                cardDistributionService,
                pokerRoundRepository,
                new MatchCommandInvoker());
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
                cardDistributionService,
                pokerRoundRepository,
                new MatchCommandInvoker());
    }

    @Autowired
    public MatchService(MatchRepository matchRepository,
                        AvailableMatchesProvider availableMatchesProvider,
                        PlayerRepository playerRepository,
                        UserRepository userRepository,
                        CardDistributionService cardDistributionService,
                        PokerRoundRepository pokerRoundRepository,
                        MatchCommandInvoker commandInvoker) {
        this.matchRepository = matchRepository;
        this.availableMatchesProvider = availableMatchesProvider;
        this.playerRepository = playerRepository;
        this.userRepository = userRepository;
        this.cardDistributionService = cardDistributionService;
        this.pokerRoundRepository = pokerRoundRepository;
        this.commandInvoker = commandInvoker;
    }

    @Transactional
    public MatchEntryResponse joinMatch(Long matchId, Long userId) {
        MatchCommand<MatchEntryResponse> command = new JoinMatchCommand(
                matchId, userId, matchRepository, userRepository, playerRepository);

        MatchEntryResponse response = commandInvoker.invoke(command);
        invalidateAvailableMatchesAfterCommit();
        return response;
    }

    @Transactional
    public ApiResponse startMatch(Long matchId, Long requestingPlayerId) {
        MatchCommand<ApiResponse> command = new StartMatchCommand(
                matchId, requestingPlayerId, matchRepository, cardDistributionService);

        ApiResponse response = commandInvoker.invoke(command);
        invalidateAvailableMatchesAfterCommit();
        return response;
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