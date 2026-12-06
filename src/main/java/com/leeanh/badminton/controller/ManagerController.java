package com.leeanh.badminton.controller;

import com.leeanh.badminton.dto.request.CourtRequest;
import com.leeanh.badminton.dto.request.TimeSlotRequest;
import com.leeanh.badminton.dto.response.*;
import com.leeanh.badminton.service.BookingService;
import com.leeanh.badminton.service.CourtService;
import com.leeanh.badminton.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/manager")
@RequiredArgsConstructor
@Tag(name = "Court & Operations Management", description = "Manager/Admin endpoints for courts, time slots, images, and KPI dashboard")
public class ManagerController {

    private final CourtService courtService;
    private final BookingService bookingService;
    private final FileService fileService;

    @Operation(summary = "Create a new badminton court")
    @PostMapping("/courts")
    public ResponseEntity<ApiResponse<CourtResponse>> createCourt(@Valid @RequestBody CourtRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Court created successfully", courtService.createCourt(request)));
    }

    @Operation(summary = "Update an existing badminton court")
    @PutMapping("/courts/{id}")
    public ResponseEntity<ApiResponse<CourtResponse>> updateCourt(
            @PathVariable Long id,
            @Valid @RequestBody CourtRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Court updated successfully", courtService.updateCourt(id, request)));
    }

    @Operation(summary = "Delete a court (only if no bookings exist)")
    @DeleteMapping("/courts/{id}")
    public ResponseEntity<Void> deleteCourt(@PathVariable Long id) {
        courtService.deleteCourt(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Upload an image for a court (Cloudinary)")
    @PostMapping(value = "/courts/{courtId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CourtImageResponse>> uploadCourtImage(
            @PathVariable Long courtId,
            @RequestParam("file") MultipartFile file
    ) {
        CourtImageResponse uploaded = fileService.uploadCourtImage(courtId, file);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Image uploaded successfully", uploaded));
    }

    @Operation(summary = "Delete a court image")
    @DeleteMapping("/courts/{courtId}/images/{imageId}")
    public ResponseEntity<Void> deleteCourtImage(@PathVariable Long courtId, @PathVariable Long imageId) {
        fileService.deleteCourtImage(courtId, imageId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Create a new time slot")
    @PostMapping("/time-slots")
    public ResponseEntity<ApiResponse<TimeSlotResponse>> createTimeSlot(@Valid @RequestBody TimeSlotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Time slot created successfully", courtService.createTimeSlot(request)));
    }

    @Operation(summary = "Update an existing time slot")
    @PutMapping("/time-slots/{id}")
    public ResponseEntity<ApiResponse<TimeSlotResponse>> updateTimeSlot(
            @PathVariable Long id,
            @Valid @RequestBody TimeSlotRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Time slot updated successfully", courtService.updateTimeSlot(id, request)));
    }

    @Operation(summary = "Get arena revenue and booking analytics summary")
    @GetMapping("/dashboard/stats")
    public ResponseEntity<ApiResponse<DashboardStatsResponse>> getDashboardStats() {
        return ResponseEntity.ok(ApiResponse.ok("Dashboard stats retrieved successfully", bookingService.getDashboardStats()));
    }
}
