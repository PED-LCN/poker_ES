package engenharia.de.software.poker.api.repository;

import engenharia.de.software.poker.api.model.entity.PokerRound;
import engenharia.de.software.poker.api.model.enums.RoundStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PokerRoundRepository extends JpaRepository<PokerRound, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from PokerRound r where r.id = :id")
    java.util.Optional<PokerRound> findForUpdateById(@org.springframework.data.repository.query.Param("id") Long id);

    java.util.Optional<PokerRound> findFirstByMatchIdOrderByIdDesc(Long matchId);

    boolean existsByMatchId(Long matchId);
    boolean existsByMatchIdAndStatusNot(Long matchId, RoundStatus status);
}
