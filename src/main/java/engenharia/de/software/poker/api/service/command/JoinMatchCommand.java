package engenharia.de.software.poker.api.service.command;

import engenharia.de.software.poker.api.dto.match.MatchEntryResponse;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import engenharia.de.software.poker.api.exception.ResourceNotFoundException;
import engenharia.de.software.poker.api.exception.TableFullException;
import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.Player;
import engenharia.de.software.poker.api.model.entity.PokerTable;
import engenharia.de.software.poker.api.model.entity.User;
import engenharia.de.software.poker.api.repository.MatchRepository;
import engenharia.de.software.poker.api.repository.PlayerRepository;
import engenharia.de.software.poker.api.repository.UserRepository;

public class JoinMatchCommand implements MatchCommand<MatchEntryResponse> {

    private final Long matchId;
    private final Long userId;
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;

    public JoinMatchCommand(
            Long matchId,
            Long userId,
            MatchRepository matchRepository,
            UserRepository userRepository,
            PlayerRepository playerRepository) {
        this.matchId = matchId;
        this.userId = userId;
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.playerRepository = playerRepository;
    }

    @Override
    public MatchEntryResponse execute() {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found."));

        match.validateCanJoin();

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        if (playerRepository.existsByMatchIdAndUserId(matchId, userId)) {
            throw new InvalidMatchStateException("User has already joined this match.");
        }

        PokerTable table = match.getPokerTable();
        if (table == null || !table.isAvailable()) {
            throw new TableFullException("Cannot join. The table is full.");
        }

        Player player = new Player();
        player.setUser(user);
        player.setMatch(match);
        player = playerRepository.save(player);

        table.addPlayer(player);
        matchRepository.save(match);

        return new MatchEntryResponse(true, "Player successfully joined the match.", matchId, player.getId());
    }

    @Override
    public String getCommandName() {
        return "JOIN_MATCH[matchId=" + matchId + ", userId=" + userId + "]";
    }
}