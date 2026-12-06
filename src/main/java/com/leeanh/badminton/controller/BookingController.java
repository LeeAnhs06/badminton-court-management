package com.leeanh.badminton.controller;

import com.leeanh.badminton.dto.request.BookingActionRequest;
import com.leeanh.badminton.dto.request.BookingRequest;
import com.leeanh.badminton.dto.request.PaymentRequest;
import com.leeanh.badminton.dto.response.ApiResponse;
import com.leeanh.badminton.dto.response.BookingResponse;
import com.leeanh.badminton.dto.response.PageResponse;
import com.leeanh.badminton.entity.enums.BookingStatus;
import com.leeanh.badminton.entity.enums.Role;
import com.leeanh.badminton.security.CustomUserDetails;
import com.leeanh.badminton.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@Tag(name = "Bookings", description = "Customer court reservations, payments, cancellations, and manager approvals")
public class BookingController {

    private final BookingService bookingService;

    @Operation(summary = "Create a new court booking (concurrency-protected)")
    @PostMapping("/api/v1/customer/bookings")
    public ResponseEntity<ApiResponse<BookingResponse>> createBooking(
            @Valid @RequestBody BookingRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        BookingResponse booking = bookingService.createBooking(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Booking created successfully", booking));
    }

    @Operation(summary = "Get paginated booking history of the current user")
    @GetMapping("/api/v1/customer/bookings/my-bookings")
    public ResponseEntity<ApiResponse<PageResponse<BookingResponse>>> getMyBookings(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        PageResponse<BookingResponse> bookings = bookingService.getMyBookings(principal.getId(), status, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Bookings retrieved successfully", bookings));
    }

    @Operation(summary = "Get booking details by ID")
    @GetMapping("/api/v1/customer/bookings/{id}")
    public ResponseEntity<ApiResponse<BookingResponse>> getBookingById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        BookingResponse booking = bookingService.getBookingById(id, principal.getId(), isManagerOrAdmin(principal));
        return ResponseEntity.ok(ApiResponse.ok("Booking retrieved successfully", booking));
    }

    @Operation(summary = "Cancel a pending or confirmed booking")
    @PutMapping("/api/v1/customer/bookings/{id}/cancel")
    public ResponseEntity<ApiResponse<BookingResponse>> cancelBooking(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid BookingActionRequest actionRequest,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        String reason = actionRequest != null ? actionRequest.getReason() : null;
        BookingResponse cancelled = bookingService.cancelBooking(
                id, principal.getId(), isManagerOrAdmin(principal), reason
        );
        return ResponseEntity.ok(ApiResponse.ok("Booking cancelled successfully", cancelled));
    }

    @Operation(summary = "Record payment for a booking")
    @PostMapping("/api/v1/customer/bookings/{id}/pay")
    public ResponseEntity<ApiResponse<BookingResponse>> payBooking(
            @PathVariable Long id,
            @Valid @RequestBody PaymentRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        BookingResponse paid = bookingService.payBooking(id, principal.getId(), isManagerOrAdmin(principal), request);
        return ResponseEntity.ok(ApiResponse.ok("Payment recorded successfully", paid));
    }

    @Operation(summary = "List and filter all bookings (Manager / Admin)")
    @GetMapping("/api/v1/manager/bookings")
    public ResponseEntity<ApiResponse<PageResponse<BookingResponse>>> searchManagerBookings(
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) Long courtId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        PageResponse<BookingResponse> bookings = bookingService.searchManagerBookings(
                status, courtId, date, keyword, page, size
        );
        return ResponseEntity.ok(ApiResponse.ok("Bookings retrieved successfully", bookings));
    }

    @Operation(summary = "Approve a pending booking (Manager / Admin)")
    @PutMapping("/api/v1/manager/bookings/{id}/approve")
    public ResponseEntity<ApiResponse<BookingResponse>> approveBooking(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Booking approved successfully", bookingService.approveBooking(id)));
    }

    @Operation(summary = "Reject a pending booking (Manager / Admin)")
    @PutMapping("/api/v1/manager/bookings/{id}/reject")
    public ResponseEntity<ApiResponse<BookingResponse>> rejectBooking(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid BookingActionRequest actionRequest
    ) {
        String reason = actionRequest != null ? actionRequest.getReason() : null;
        return ResponseEntity.ok(ApiResponse.ok("Booking rejected successfully", bookingService.rejectBooking(id, reason)));
    }

    @Operation(summary = "Mark a confirmed booking as completed (Manager / Admin)")
    @PutMapping("/api/v1/manager/bookings/{id}/complete")
    public ResponseEntity<ApiResponse<BookingResponse>> completeBooking(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Booking completed successfully", bookingService.completeBooking(id)));
    }

    private boolean isManagerOrAdmin(CustomUserDetails principal) {
        Role role = principal.getUser().getRole();
        return role == Role.MANAGER || role == Role.ADMIN;
    }
}
