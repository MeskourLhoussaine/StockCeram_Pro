package com.stockceram.repository;

import com.stockceram.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    List<StockMovement> findByProductIdOrderByMovementDateDesc(Long productId);

    Page<StockMovement> findByProductId(Long productId, Pageable pageable);

    /**
     * Charge les mouvements avec JOIN FETCH sur product et performedBy
     * pour éviter les LazyInitializationException dans le thread JavaFX.
     */
    @Query("""
        SELECT sm FROM StockMovement sm
        JOIN FETCH sm.product p
        LEFT JOIN FETCH sm.performedBy u
        WHERE sm.movementDate BETWEEN :startDate AND :endDate
        ORDER BY sm.movementDate DESC
    """)
    List<StockMovement> findMovementsInRange(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT sm FROM StockMovement sm
        JOIN FETCH sm.product p
        LEFT JOIN FETCH sm.performedBy u
        WHERE sm.movementType = :type
        ORDER BY sm.movementDate DESC
    """)
    List<StockMovement> findByMovementTypeOrderByMovementDateDesc(
            @Param("type") StockMovement.MovementType type
    );

    @Query("""
        SELECT sm FROM StockMovement sm
        JOIN FETCH sm.product p
        LEFT JOIN FETCH sm.performedBy u
        WHERE p.id = :productId
        ORDER BY sm.movementDate DESC
    """)
    List<StockMovement> findByProductIdWithDetails(@Param("productId") Long productId);
}
