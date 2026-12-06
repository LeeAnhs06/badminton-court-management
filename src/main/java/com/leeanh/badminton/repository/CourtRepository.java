package com.leeanh.badminton.repository;

import com.leeanh.badminton.entity.Court;
import com.leeanh.badminton.entity.enums.CourtType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface CourtRepository extends JpaRepository<Court, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Court c WHERE c.id = :id")
    Optional<Court> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT c FROM Court c
            WHERE (:availableOnly = false OR c.available = true)
              AND (:keyword IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(c.location) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:courtType IS NULL OR c.courtType = :courtType)
              AND (:minPrice IS NULL OR c.pricePerHour >= :minPrice)
              AND (:maxPrice IS NULL OR c.pricePerHour <= :maxPrice)
            """)
    Page<Court> searchCourts(
            @Param("keyword") String keyword,
            @Param("courtType") CourtType courtType,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("availableOnly") boolean availableOnly,
            Pageable pageable
    );
}
