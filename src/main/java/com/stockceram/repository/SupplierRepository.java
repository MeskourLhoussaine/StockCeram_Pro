package com.stockceram.repository;

import com.stockceram.entity.Supplier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    Optional<Supplier> findByCode(String code);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);

    List<Supplier> findByActiveTrue();

    Page<Supplier> findByActiveTrue(Pageable pageable);

    @Query("""
        SELECT s FROM Supplier s
        WHERE s.active = true
        AND (
            LOWER(s.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(s.code) LIKE LOWER(CONCAT('%', :search, '%'))
        )
    """)
    Page<Supplier> searchSuppliers(@Param("search") String search, Pageable pageable);
}
