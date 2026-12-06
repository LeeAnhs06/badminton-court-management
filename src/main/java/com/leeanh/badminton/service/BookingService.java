package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.request.BookingRequest;
import com.leeanh.badminton.dto.request.PaymentRequest;
import com.leeanh.badminton.dto.response.BookingResponse;
import com.leeanh.badminton.dto.response.DashboardStatsResponse;
import com.leeanh.badminton.dto.response.PageResponse;
import com.leeanh.badminton.entity.enums.BookingStatus;

import java.time.LocalDate;

public interface BookingService {
    BookingResponse createBooking(Long userId, BookingRequest request);

    BookingResponse getBookingById(Long bookingId, Long requesterId, boolean isManagerOrAdmin);

    PageResponse<BookingResponse> getMyBookings(Long userId, BookingStatus status, int page, int size);

    BookingResponse cancelBooking(Long bookingId, Long requesterId, boolean isManagerOrAdmin, String reason);

    BookingResponse payBooking(Long bookingId, Long requesterId, boolean isManagerOrAdmin, PaymentRequest request);

    PageResponse<BookingResponse> searchManagerBookings(
            BookingStatus status,
            Long courtId,
            LocalDate date,
            String keyword,
            int page,
            int size
    );

    BookingResponse approveBooking(Long bookingId);

    BookingResponse rejectBooking(Long bookingId, String reason);

    BookingResponse completeBooking(Long bookingId);

    DashboardStatsResponse getDashboardStats();
}
