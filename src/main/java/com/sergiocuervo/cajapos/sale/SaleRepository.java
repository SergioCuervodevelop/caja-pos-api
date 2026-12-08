package com.sergiocuervo.cajapos.sale;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    @EntityGraph(attributePaths = {"items", "cashier"})
    Optional<Sale> findWithItemsById(Long id);

    @EntityGraph(attributePaths = {"items", "cashier"})
    List<Sale> findBySessionIdOrderByCreatedAtDesc(Long sessionId);

    long countBySessionIdAndStatus(Long sessionId, SaleStatus status);

    /** Totales por medio de pago calculados en la base de datos (no se cargan todas las ventas). */
    @Query("""
            select s.paymentMethod as method, count(s) as count, sum(s.total) as total
            from Sale s
            where s.session.id = :sessionId and s.status = :status
            group by s.paymentMethod
            """)
    List<PaymentSummary> summarize(@Param("sessionId") Long sessionId, @Param("status") SaleStatus status);

    interface PaymentSummary {
        PaymentMethod getMethod();

        long getCount();

        BigDecimal getTotal();
    }
}
