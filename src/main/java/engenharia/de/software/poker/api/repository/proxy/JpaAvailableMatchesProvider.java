package engenharia.de.software.poker.api.repository.proxy;

import engenharia.de.software.poker.api.model.entity.Match;
import engenharia.de.software.poker.api.model.entity.MatchStatus;
import engenharia.de.software.poker.api.repository.MatchRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class JpaAvailableMatchesProvider implements AvailableMatchesProvider {
    private final MatchRepository repository;

    public JpaAvailableMatchesProvider(MatchRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Match> findAvailableMatches(MatchStatus status) {
        return repository.findByState(status).stream()
                .filter(match -> match.getPokerTable() != null && match.getPokerTable().isAvailable())
                .toList();
    }
}
