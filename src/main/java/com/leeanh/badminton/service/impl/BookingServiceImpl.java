package com.leeanh.badminton.service.impl;

import com.leeanh.badminton.dto.request.BookingRequest;
import com.leeanh.badminton.dto.request.PaymentRequest;
import com.leeanh.badminton.dto.response.BookingResponse;
import com.leeanh.badminton.dto.response.DashboardStatsResponse;
import com.leeanh.badminton.dto.response.PageResponse;
import com.leeanh.badminton.entity.Booking;
import com.leeanh.badminton.entity.Court;
import com.leeanh.badminton.entity.TimeSlot;
import com.leeanh.badminton.entity.User;
import com.leeanh.badminton.entity.enums.BookingStatus;
import com.leeanh.badminton.entity.enums.PaymentMethod;
import com.leeanh.badminton.entity.enums.PaymentStatus;
import com.leeanh.badminton.exception.BadRequestException;
import com.leeanh.badminton.exception.ConflictException;
import com.leeanh.badminton.exception.ForbiddenException;
import com.leeanh.badminton.exception.NotFoundException;
import com.leeanh.badminton.repository.BookingRepository;
import com.leeanh.badminton.repository.CourtRepository;
import com.leeanh.badminton.repository.TimeSlotRepository;
import com.leeanh.badminton.repository.UserRepository;
import com.leeanh.badminton.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CODE_DATE_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;
    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final CourtRepository courtRepository;
    private final TimeSlotRepository timeSlotRepository;

    @Override
    @Transactional
    public BookingResponse createBooking(Long userId, BookingRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        // Pessimistic write lock serializes concurrent booking attempts on the same court.
        Court court = courtRepository.findByIdForUpdate(request.getCourtId())
                .orElseThrow(() -> new NotFoundException("Court not found"));

        if (!court.isAvailable()) {
            throw new BadRequestException("Court is currently unavailable for booking");
        }

        TimeSlot timeSlot = timeSlotRepository.findById(request.getTimeSlotId())
                .orElseThrow(() -> new NotFoundException("Time slot not found"));

        if (!timeSlot.isActive()) {
            throw new BadRequestException("Selected time slot is inactive");
        }

        LocalDate today = LocalDate.now();
        if (request.getBookingDate().isBefore(today)) {
            throw new BadRequestException("Cannot book a date in the past");
        }
        if (request.getBookingDate().isEqual(today) && timeSlot.getStartTime().isBefore(LocalTime.now())) {
            throw new BadRequestException("Cannot book a time slot in the past");
        }

        boolean isConflict = bookingRepository.existsByCourtIdAndBookingDateAndTimeSlotIdAndStatusIn(
                court.getId(),
                request.getBookingDate(),
                timeSlot.getId(),
                ACTIVE_BOOKING_STATUSES
        );
        if (isConflict) {
            throw new ConflictException("Court is already booked for this date and time slot");
        }

        BigDecimal totalPrice = calculatePrice(court.getPricePerHour(), timeSlot);

        Booking booking = Booking.builder()
                .bookingCode(generateBookingCode(request.getBookingDate()))
                .user(user)
                .court(court)
                .bookingDate(request.getBookingDate())
                .timeSlot(timeSlot)
                .totalPrice(totalPrice)
                .status(BookingStatus.PENDING)
                .paymentStatus(PaymentStatus.UNPAID)
                .notes(request.getNotes())
                .build();

        return mapToResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long bookingId, Long requesterId, boolean isManagerOrAdmin) {
        Booking booking = findBookingWithDetailsOrThrow(bookingId);
        verifyAccess(booking, requesterId, isManagerOrAdmin);
        return mapToResponse(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> getMyBookings(Long userId, BookingStatus status, int page, int size) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException("User not found");
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BookingResponse> result = bookingRepository
                .findByUserIdAndOptionalStatus(userId, status, pageable)
                .map(this::mapToResponse);
        return PageResponse.from(result);
    }

    @Override
    @Transactional
    public BookingResponse cancelBooking(Long bookingId, Long requesterId, boolean isManagerOrAdmin, String reason) {
        Booking booking = findBookingWithDetailsOrThrow(bookingId);
        verifyAccess(booking, requesterId, isManagerOrAdmin);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new ConflictException("Booking is already cancelled");
        }
        if (booking.getStatus() != BookingStatus.PENDING && booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BadRequestException("Only pending or confirmed bookings can be cancelled");
        }

        if (!isManagerOrAdmin) {
            LocalDate today = LocalDate.now();
            if (booking.getBookingDate().isBefore(today)
                    || (booking.getBookingDate().isEqual(today)
                    && booking.getTimeSlot().getStartTime().isBefore(LocalTime.now()))) {
                throw new BadRequestException("Cannot cancel a booking that has already started or passed");
            }
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancellationReason(reason);
        if (booking.getPaymentStatus() == PaymentStatus.PAID) {
            booking.setPaymentStatus(PaymentStatus.REFUNDED);
        }

        return mapToResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public BookingResponse payBooking(Long bookingId, Long requesterId, boolean isManagerOrAdmin, PaymentRequest request) {
        Booking booking = findBookingWithDetailsOrThrow(bookingId);
        verifyAccess(booking, requesterId, isManagerOrAdmin);

        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.REJECTED) {
            throw new BadRequestException("Cannot pay for a cancelled or rejected booking");
        }
        if (booking.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ConflictException("Booking is already paid");
        }

        booking.setPaymentMethod(request.getPaymentMethod());
        booking.setPaymentStatus(PaymentStatus.PAID);
        return mapToResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> searchManagerBookings(
            BookingStatus status,
            Long courtId,
            LocalDate date,
            String keyword,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<BookingResponse> result = bookingRepository
                .searchManagerBookings(status, courtId, date, cleanKeyword, pageable)
                .map(this::mapToResponse);
        return PageResponse.from(result);
    }

    @Override
    @Transactional
    public BookingResponse approveBooking(Long bookingId) {
        Booking booking = findBookingWithDetailsOrThrow(bookingId);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BadRequestException("Only pending bookings can be approved");
        }

        boolean conflict = bookingRepository.existsByCourtIdAndBookingDateAndTimeSlotIdAndStatusInAndIdNot(
                booking.getCourt().getId(),
                booking.getBookingDate(),
                booking.getTimeSlot().getId(),
                ACTIVE_BOOKING_STATUSES,
                booking.getId()
        );
        if (conflict) {
            throw new ConflictException("Another active booking already occupies this slot");
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        return mapToResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public BookingResponse rejectBooking(Long bookingId, String reason) {
        Booking booking = findBookingWithDetailsOrThrow(bookingId);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BadRequestException("Only pending bookings can be rejected");
        }

        booking.setStatus(BookingStatus.REJECTED);
        booking.setCancellationReason(reason);
        if (booking.getPaymentStatus() == PaymentStatus.PAID) {
            booking.setPaymentStatus(PaymentStatus.REFUNDED);
        }
        return mapToResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public BookingResponse completeBooking(Long bookingId) {
        Booking booking = findBookingWithDetailsOrThrow(bookingId);
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BadRequestException("Only confirmed bookings can be marked as completed");
        }

        booking.setStatus(BookingStatus.COMPLETED);
        if (booking.getPaymentStatus() == PaymentStatus.UNPAID) {
            booking.setPaymentStatus(PaymentStatus.PAID);
            if (booking.getPaymentMethod() == null) {
                booking.setPaymentMethod(PaymentMethod.CASH);
            }
        }
        return mapToResponse(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardStatsResponse getDashboardStats() {
        long totalCourts = courtRepository.count();
        long activeCourts = courtRepository.findAll().stream().filter(Court::isAvailable).count();
        long totalUsers = userRepository.count();
        long totalBookings = bookingRepository.count();

        List<DashboardStatsResponse.TopCourtStat> topCourts = bookingRepository
                .findTopCourtStats(PageRequest.of(0, 5))
                .stream()
                .map(row -> DashboardStatsResponse.TopCourtStat.builder()
                        .courtId((Long) row[0])
                        .courtName((String) row[1])
                        .bookingCount((Long) row[2])
                        .revenue((BigDecimal) row[3])
                        .build())
                .toList();

        return DashboardStatsResponse.builder()
                .totalCourts(totalCourts)
                .activeCourts(activeCourts)
                .totalUsers(totalUsers)
                .totalBookings(totalBookings)
                .pendingBookings(bookingRepository.countByStatus(BookingStatus.PENDING))
                .confirmedBookings(bookingRepository.countByStatus(BookingStatus.CONFIRMED))
                .completedBookings(bookingRepository.countByStatus(BookingStatus.COMPLETED))
                .cancelledBookings(bookingRepository.countByStatus(BookingStatus.CANCELLED))
                .todayBookings(bookingRepository.countByBookingDate(LocalDate.now()))
                .totalRevenue(bookingRepository.sumTotalPriceByPaymentStatus(PaymentStatus.PAID))
                .topCourts(topCourts)
                .build();
    }

    private BigDecimal calculatePrice(BigDecimal pricePerHour, TimeSlot timeSlot) {
        long minutes = Duration.between(timeSlot.getStartTime(), timeSlot.getEndTime()).toMinutes();
        return pricePerHour
                .multiply(BigDecimal.valueOf(minutes))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private String generateBookingCode(LocalDate date) {
        String randomSuffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "BK-" + date.format(CODE_DATE_FORMATTER) + "-" + randomSuffix;
    }

    private Booking findBookingWithDetailsOrThrow(Long bookingId) {
        return bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking not found"));
    }

    private void verifyAccess(Booking booking, Long requesterId, boolean isManagerOrAdmin) {
        if (!isManagerOrAdmin && !booking.getUser().getId().equals(requesterId)) {
            throw new ForbiddenException("You do not have permission to access this booking");
        }
    }

    private BookingResponse mapToResponse(Booking booking) {
        TimeSlot slot = booking.getTimeSlot();
        String slotDisplay = slot.getStartTime().format(TIME_FORMATTER) + " - " + slot.getEndTime().format(TIME_FORMATTER);

        return BookingResponse.builder()
                .id(booking.getId())
                .bookingCode(booking.getBookingCode())
                .courtId(booking.getCourt().getId())
                .courtName(booking.getCourt().getName())
                .courtLocation(booking.getCourt().getLocation())
                .userId(booking.getUser().getId())
                .username(booking.getUser().getUsername())
                .customerName(booking.getUser().getFullName())
                .bookingDate(booking.getBookingDate())
                .timeSlotId(slot.getId())
                .timeSlot(slotDisplay)
                .totalPrice(booking.getTotalPrice())
                .status(booking.getStatus().name())
                .paymentStatus(booking.getPaymentStatus().name())
                .paymentMethod(booking.getPaymentMethod() != null ? booking.getPaymentMethod().name() : null)
                .notes(booking.getNotes())
                .cancellationReason(booking.getCancellationReason())
                .createdAt(booking.getCreatedAt())
                .build();
    }
}
