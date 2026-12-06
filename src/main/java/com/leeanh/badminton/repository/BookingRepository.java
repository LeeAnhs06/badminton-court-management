package com.leeanh.badminton.repository;

import com.leeanh.badminton.entity.Booking;
import com.leeanh.badminton.entity.enums.BookingStatus;
import com.leeanh.badminton.entity.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"user", "court", "timeSlot"})
    Optional<Booking> findWithDetailsById(Long id);

    boolean existsByCourtIdAndBookingDateAndTimeSlotIdAndStatusIn(
            Long courtId,
            LocalDate bookingDate,
            Long timeSlotId,
            List<BookingStatus> statuses
    );

    boolean existsByCourtIdAndBookingDateAndTimeSlotIdAndStatusInAndIdNot(
            Long courtId,
            LocalDate bookingDate,
            Long timeSlotId,
            List<BookingStatus> statuses,
            Long excludeBookingId
    );

    @Query("""
            SELECT b.timeSlot.id FROM Booking b
            WHERE b.court.id = :courtId
              AND b.bookingDate = :bookingDate
              AND b.status IN :statuses
            """)
    List<Long> findBookedTimeSlotIds(
            @Param("courtId") Long courtId,
            @Param("bookingDate") LocalDate bookingDate,
            @Param("statuses") List<BookingStatus> statuses
    );

    @EntityGraph(attributePaths = {"user", "court", "timeSlot"})
    @Query("""
            SELECT b FROM Booking b
            WHERE b.user.id = :userId
              AND (:status IS NULL OR b.status = :status)
            """)
    Page<Booking> findByUserIdAndOptionalStatus(
            @Param("userId") Long userId,
            @Param("status") BookingStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"user", "court", "timeSlot"})
    @Query("""
            SELECT b FROM Booking b
            WHERE (:status IS NULL OR b.status = :status)
              AND (:courtId IS NULL OR b.court.id = :courtId)
              AND (:bookingDate IS NULL OR b.bookingDate = :bookingDate)
              AND (:keyword IS NULL OR LOWER(b.bookingCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(b.user.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(b.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(b.court.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Booking> searchManagerBookings(
            @Param("status") BookingStatus status,
            @Param("courtId") Long courtId,
            @Param("bookingDate") LocalDate bookingDate,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    long countByStatus(BookingStatus status);

    long countByBookingDate(LocalDate date);

    boolean existsByUserId(Long userId);

    boolean existsByCourtId(Long courtId);

    @Query("SELECT COALESCE(SUM(b.totalPrice), 0) FROM Booking b WHERE b.paymentStatus = :paymentStatus")
    BigDecimal sumTotalPriceByPaymentStatus(@Param("paymentStatus") PaymentStatus paymentStatus);

    @Query("""
            SELECT b.court.id, b.court.name, COUNT(b), COALESCE(SUM(CASE WHEN b.paymentStatus = 'PAID' THEN b.totalPrice ELSE 0 END), 0)
            FROM Booking b
            WHERE b.status <> 'CANCELLED' AND b.status <> 'REJECTED'
            GROUP BY b.court.id, b.court.name
            ORDER BY COUNT(b) DESC
            """)
    List<Object[]> findTopCourtStats(Pageable pageable);
}
