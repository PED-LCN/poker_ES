package engenharia.de.software.poker.api.service.command;

import engenharia.de.software.poker.api.dto.match.ApiResponse;
import engenharia.de.software.poker.api.exception.NotEnoughPlayersException;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.exception.UnauthorizedActionException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.service.CardDistributionService;

import java.util.Objects;

public class StartMatchCommand implements MatchCommand<ApiResponse> {

    private final Long matchId;
    private final Long requestingPlayerId;
    private final MatchRepository matchRepository;
    private final engenharia.de.software.poker.api.observer.MatchStartSubject subject;

    public StartMatchCommand(
            Long matchId,
            Long requestingPlayerId,
            MatchRepository matchRepository,
            CardDistributionService cardDistributionService) {
        this.matchId = matchId;
        this.requestingPlayerId = requestingPlayerId;
        this.matchRepository = matchRepository;
        this.subject = new engenharia.de.software.poker.api.observer.MatchStartEventPublisher(
                java.util.List.of(new engenharia.de.software.poker.api.observer.InitialCardDistributionObserver(cardDistributionService)));
    }

    public StartMatchCommand(Long matchId, Long requestingPlayerId, MatchRepository matchRepository,
                             engenharia.de.software.poker.api.observer.MatchStartSubject subject) {
        this.matchId = matchId;
        this.requestingPlayerId = requestingPlayerId;
        this.matchRepository = matchRepository;
        this.subject = subject;
    }

    @Override
    public ApiResponse execute() {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found."));

        match.validateCanStart();
        validateCreator(match);

        PokerTable table = match.getPokerTable();
        if (table == null || table.getPlayers().size() < table.getMinPlayersToStart()) {
            throw new NotEnoughPlayersException("Not enough players to start the match.");
        }

        match.start();
        Match savedMatch = matchRepository.save(match);
        subject.notifyMatchStarted(savedMatch);

        return new ApiResponse(true, "Match started and cards distributed successfully.");
    }

    private void validateCreator(Match match) {
        Player creator = match.getCreator();
        if (creator == null || !Objects.equals(creator.getId(), requestingPlayerId)
                || creator.getMatch() == null || !Objects.equals(creator.getMatch().getId(), matchId)) {
            throw new UnauthorizedActionException("Only the match creator can change the match state.");
        }
    }

    @Override
    public String getCommandName() {
        return "START_MATCH[matchId=" + matchId + ", requestingPlayerId=" + requestingPlayerId + "]";
    }
}