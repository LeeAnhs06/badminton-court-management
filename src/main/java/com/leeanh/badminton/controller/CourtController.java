package com.leeanh.badminton.controller;

import com.leeanh.badminton.dto.response.*;
import com.leeanh.badminton.entity.enums.CourtType;
import com.leeanh.badminton.service.CourtService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Courts & Schedule (Public)", description = "Browse courts, filter by type/price, and check real-time slot availability")
public class CourtController {

    private final CourtService courtService;

    @Operation(summary = "Search and paginate badminton courts")
    @GetMapping("/courts")
    public ResponseEntity<ApiResponse<PageResponse<CourtResponse>>> searchCourts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) CourtType courtType,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir
    ) {
        PageResponse<CourtResponse> courts = courtService.searchCourts(
                keyword, courtType, minPrice, maxPrice, availableOnly, page, size, sortBy, sortDir
        );
        return ResponseEntity.ok(ApiResponse.ok("Courts retrieved successfully", courts));
    }

    @Operation(summary = "Get court details and slot availability for a specific date")
    @GetMapping("/courts/{id}")
    public ResponseEntity<ApiResponse<CourtDetailResponse>> getCourtDetail(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        CourtDetailResponse detail = courtService.getCourtDetailWithAvailability(id, date);
        return ResponseEntity.ok(ApiResponse.ok("Court detail retrieved successfully", detail));
    }

    @Operation(summary = "List configured court time slots")
    @GetMapping("/time-slots")
    public ResponseEntity<ApiResponse<List<TimeSlotResponse>>> getTimeSlots(
            @RequestParam(defaultValue = "true") boolean activeOnly
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Time slots retrieved successfully", courtService.getTimeSlots(activeOnly)));
    }
}
