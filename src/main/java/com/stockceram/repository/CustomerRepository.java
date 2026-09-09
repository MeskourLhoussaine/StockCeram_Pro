package com.stockceram.repository;

import com.stockceram.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByPhone(String phone);

    boolean existsByPhone(String phone);

    List<Customer> findByActiveTrue();

    @Query("""
        SELECT c FROM Customer c
        WHERE c.active = true
          AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%'))
           OR c.phone LIKE CONCAT('%', :q, '%'))
        ORDER BY c.name
    """)
    Page<Customer> search(@Param("q") String query, Pageable pageable);

    @Query("""
        SELECT c FROM Customer c
        WHERE c.active = true
        ORDER BY c.name
    """)
    List<Customer> findAllActiveOrdered();
}
