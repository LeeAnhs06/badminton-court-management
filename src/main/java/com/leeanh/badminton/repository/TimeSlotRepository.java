package com.leeanh.badminton.repository;

import com.leeanh.badminton.entity.TimeSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalTime;
import java.util.List;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {

    List<TimeSlot> findByActiveTrueOrderByStartTimeAsc();

    List<TimeSlot> findAllByOrderByStartTimeAsc();

    @Query("""
            SELECT COUNT(t) > 0 FROM TimeSlot t
            WHERE (:excludeId IS NULL OR t.id <> :excludeId)
              AND t.startTime < :endTime
              AND t.endTime > :startTime
            """)
    boolean existsOverlappingSlot(
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("excludeId") Long excludeId
    );
}
