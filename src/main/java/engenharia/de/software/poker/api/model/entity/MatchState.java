package engenharia.de.software.poker.api.model.entity;

public interface MatchState {
    void validateCanJoin();
    void validateCanStart();
    void validateCanFinish();
    default MatchStatus start() {
        validateCanStart();
        return MatchStatus.IN_PROGRESS;
    }
    default MatchStatus finish() {
        validateCanFinish();
        return MatchStatus.FINISHED;
    }
}
