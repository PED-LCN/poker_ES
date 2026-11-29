package engenharia.de.software.poker.api.model.entity;

import jakarta.persistence.*;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import lombok.*;

@Entity
@Table(name = "matches")
@NoArgsConstructor
@AllArgsConstructor
@Getter
public class Match {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private MatchStatus state = MatchStatus.WAITING_PLAYERS;

    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "table_id", referencedColumnName = "id")
    @Setter
    private PokerTable pokerTable;

    @ManyToOne
    @JoinColumn(name = "creator_id")
    @Setter
    private Player creator;

    public void start() {
        state = currentState().start();
    }

    public void finish() {
        state = currentState().finish();
    }

    public void validateCanJoin() {
        currentState().validateCanJoin();
    }

    public void validateCanStart() {
        currentState().validateCanStart();
    }

    public void validateCanFinish() {
        currentState().validateCanFinish();
    }

    private MatchState currentState() {
        if (state == null) {
            throw new InvalidMatchStateException("Match state has not been initialized.");
        }
        return switch (state) {
            case WAITING_PLAYERS -> new WaitingPlayersState();
            case IN_PROGRESS -> new InProgressState();
            case FINISHED -> new FinishedState();
        };
    }
}
