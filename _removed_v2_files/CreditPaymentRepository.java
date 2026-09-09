package com.stockceram.repository;

import com.stockceram.entity.CreditPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface CreditPaymentRepository extends JpaRepository<CreditPayment, Long> {

    List<CreditPayment> findBySaleIdOrderByPaymentDateAsc(Long saleId);

    @Query("SELECT COALESCE(SUM(cp.amountPaid), 0) FROM CreditPayment cp WHERE cp.sale.id = :saleId")
    BigDecimal sumPaymentsBySaleId(@Param("saleId") Long saleId);
}
