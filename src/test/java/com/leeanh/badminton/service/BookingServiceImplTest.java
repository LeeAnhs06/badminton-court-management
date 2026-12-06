package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.request.BookingRequest;
import com.leeanh.badminton.dto.response.BookingResponse;
import com.leeanh.badminton.entity.Booking;
import com.leeanh.badminton.entity.Court;
import com.leeanh.badminton.entity.TimeSlot;
import com.leeanh.badminton.entity.User;
import com.leeanh.badminton.entity.enums.*;
import com.leeanh.badminton.exception.BadRequestException;
import com.leeanh.badminton.exception.ConflictException;
import com.leeanh.badminton.exception.ForbiddenException;
import com.leeanh.badminton.repository.BookingRepository;
import com.leeanh.badminton.repository.CourtRepository;
import com.leeanh.badminton.repository.TimeSlotRepository;
import com.leeanh.badminton.repository.UserRepository;
import com.leeanh.badminton.service.impl.BookingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CourtRepository courtRepository;
    @Mock
    private TimeSlotRepository timeSlotRepository;

    @InjectMocks
    private BookingServiceImpl bookingService;

    private User customer;
    private Court court;
    private TimeSlot slot;

    @BeforeEach
    void setUp() {
        customer = User.builder()
                .id(1L)
                .username("customer")
                .fullName("Minh Anh")
                .email("customer@example.com")
                .role(Role.CUSTOMER)
                .enabled(true)
                .build();

        court = Court.builder()
                .id(10L)
                .name("Court A1")
                .location("Hanoi")
                .pricePerHour(new BigDecimal("120000.00"))
                .courtType(CourtType.STANDARD)
                .surfaceType(SurfaceType.SYNTHETIC_MAT)
                .available(true)
                .build();

        slot = TimeSlot.builder()
                .id(5L)
                .startTime(LocalTime.of(18, 0))
                .endTime(LocalTime.of(19, 30))
                .active(true)
                .build();
    }

    @Test
    void createBooking_calculatesProportionalPriceAndSavesPendingBooking() {
        BookingRequest request = BookingRequest.builder()
                .courtId(10L)
                .bookingDate(LocalDate.now().plusDays(1))
                .timeSlotId(5L)
                .notes("Evening match")
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(courtRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(court));
        when(timeSlotRepository.findById(5L)).thenReturn(Optional.of(slot));
        when(bookingRepository.existsByCourtIdAndBookingDateAndTimeSlotIdAndStatusIn(
                eq(10L), eq(request.getBookingDate()), eq(5L), anyList()
        )).thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        BookingResponse response = bookingService.createBooking(1L, request);

        assertThat(response.getId()).isEqualTo(99L);
        assertThat(response.getTotalPrice()).isEqualByComparingTo("180000.00");
        assertThat(response.getStatus()).isEqualTo("PENDING");
        assertThat(response.getPaymentStatus()).isEqualTo("UNPAID");
        assertThat(response.getBookingCode()).startsWith("BK-");
    }

    @Test
    void createBooking_whenCourtUnavailable_throwsBadRequest() {
        court.setAvailable(false);
        BookingRequest request = BookingRequest.builder()
                .courtId(10L)
                .bookingDate(LocalDate.now().plusDays(1))
                .timeSlotId(5L)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(courtRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(court));

        assertThatThrownBy(() -> bookingService.createBooking(1L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("unavailable");
    }

    @Test
    void createBooking_whenSlotAlreadyBooked_throwsConflict() {
        BookingRequest request = BookingRequest.builder()
                .courtId(10L)
                .bookingDate(LocalDate.now().plusDays(1))
                .timeSlotId(5L)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(courtRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(court));
        when(timeSlotRepository.findById(5L)).thenReturn(Optional.of(slot));
        when(bookingRepository.existsByCourtIdAndBookingDateAndTimeSlotIdAndStatusIn(
                eq(10L), eq(request.getBookingDate()), eq(5L), anyList()
        )).thenReturn(true);

        assertThatThrownBy(() -> bookingService.createBooking(1L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already booked");
    }

    @Test
    void cancelBooking_byDifferentCustomer_throwsForbidden() {
        Booking booking = Booking.builder()
                .id(77L)
                .bookingCode("BK-TEST-77")
                .user(customer)
                .court(court)
                .bookingDate(LocalDate.now().plusDays(2))
                .timeSlot(slot)
                .totalPrice(new BigDecimal("180000.00"))
                .status(BookingStatus.CONFIRMED)
                .paymentStatus(PaymentStatus.PAID)
                .build();

        when(bookingRepository.findWithDetailsById(77L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.cancelBooking(77L, 999L, false, "Not mine"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void cancelBooking_whenPaid_setsRefundedPaymentStatus() {
        Booking booking = Booking.builder()
                .id(77L)
                .bookingCode("BK-TEST-77")
                .user(customer)
                .court(court)
                .bookingDate(LocalDate.now().plusDays(2))
                .timeSlot(slot)
                .totalPrice(new BigDecimal("180000.00"))
                .status(BookingStatus.CONFIRMED)
                .paymentStatus(PaymentStatus.PAID)
                .build();

        when(bookingRepository.findWithDetailsById(77L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.cancelBooking(77L, 1L, false, "Schedule conflict");

        assertThat(response.getStatus()).isEqualTo("CANCELLED");
        assertThat(response.getPaymentStatus()).isEqualTo("REFUNDED");
        assertThat(response.getCancellationReason()).isEqualTo("Schedule conflict");
    }
}
