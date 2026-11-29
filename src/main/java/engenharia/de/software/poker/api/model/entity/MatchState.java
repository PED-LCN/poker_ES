package engenharia.de.software.poker.api.model.entity;

public interface MatchState {
    void validateCanJoin();
    void validateCanStart();
    void start(Match match);
    void finish(Match match);
}
