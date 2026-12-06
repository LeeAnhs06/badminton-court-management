package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.request.CourtRequest;
import com.leeanh.badminton.dto.request.TimeSlotRequest;
import com.leeanh.badminton.dto.response.*;
import com.leeanh.badminton.entity.enums.CourtType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface CourtService {
    PageResponse<CourtResponse> searchCourts(
            String keyword,
            CourtType courtType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean availableOnly,
            int page,
            int size,
            String sortBy,
            String sortDir
    );

    CourtDetailResponse getCourtDetailWithAvailability(Long courtId, LocalDate date);

    CourtResponse createCourt(CourtRequest request);

    CourtResponse updateCourt(Long courtId, CourtRequest request);

    void deleteCourt(Long courtId);

    List<TimeSlotResponse> getTimeSlots(boolean activeOnly);

    TimeSlotResponse createTimeSlot(TimeSlotRequest request);

    TimeSlotResponse updateTimeSlot(Long id, TimeSlotRequest request);
}
