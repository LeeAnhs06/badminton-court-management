package com.leeanh.badminton.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingResponse {
    private Long id;
    private String bookingCode;
    private Long courtId;
    private String courtName;
    private String courtLocation;
    private Long userId;
    private String username;
    private String customerName;
    private LocalDate bookingDate;
    private Long timeSlotId;
    private String timeSlot;
    private BigDecimal totalPrice;
    private String status;
    private String paymentStatus;
    private String paymentMethod;
    private String notes;
    private String cancellationReason;
    private LocalDateTime createdAt;
}
