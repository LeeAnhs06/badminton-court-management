package com.leeanh.badminton.repository;

import com.leeanh.badminton.entity.CourtImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CourtImageRepository extends JpaRepository<CourtImage, Long> {
    Optional<CourtImage> findByIdAndCourtId(Long id, Long courtId);
}
