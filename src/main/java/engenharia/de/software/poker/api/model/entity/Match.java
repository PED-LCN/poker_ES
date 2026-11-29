package engenharia.de.software.poker.api.model.entity;

import jakarta.persistence.*;
import engenharia.de.software.poker.api.exception.InvalidMatchStateException;
import lombok.*;

@Entity
@Table(name = "matches")
@NoArgsConstructor
@AllArgsConstructor
@Data
public class Match {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private MatchStatus state;

    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "table_id", referencedColumnName = "id")
    private PokerTable pokerTable;

    @ManyToOne
    @JoinColumn(name = "creator_id")
    private Player creator;

    public void start() {
        currentState().start(this);
    }

    public void finish() {
        currentState().finish(this);
    }

    public void validateCanJoin() {
        currentState().validateCanJoin();
    }

    public void validateCanStart() {
        currentState().validateCanStart();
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
