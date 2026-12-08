package com.sergiocuervo.cajapos.cashsession;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CashSessionRepository extends JpaRepository<CashSession, Long> {

    Optional<CashSession> findByCashierIdAndStatus(Long cashierId, CashSessionStatus status);

    boolean existsByCashierIdAndStatus(Long cashierId, CashSessionStatus status);

    /** Trae el cajero en la misma consulta para no hacer una consulta extra por cada caja (N+1). */
    @EntityGraph(attributePaths = "cashier")
    List<CashSession> findAllByOrderByOpenedAtDesc();
}
