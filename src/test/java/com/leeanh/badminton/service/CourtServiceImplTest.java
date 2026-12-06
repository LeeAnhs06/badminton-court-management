package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.request.TimeSlotRequest;
import com.leeanh.badminton.dto.response.CourtDetailResponse;
import com.leeanh.badminton.entity.Court;
import com.leeanh.badminton.entity.TimeSlot;
import com.leeanh.badminton.entity.enums.CourtType;
import com.leeanh.badminton.entity.enums.SurfaceType;
import com.leeanh.badminton.exception.BadRequestException;
import com.leeanh.badminton.exception.ConflictException;
import com.leeanh.badminton.repository.BookingRepository;
import com.leeanh.badminton.repository.CourtRepository;
import com.leeanh.badminton.repository.TimeSlotRepository;
import com.leeanh.badminton.service.impl.CourtServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourtServiceImplTest {

    @Mock
    private CourtRepository courtRepository;
    @Mock
    private TimeSlotRepository timeSlotRepository;
    @Mock
    private BookingRepository bookingRepository;

    @InjectMocks
    private CourtServiceImpl courtService;

    @Test
    void getCourtDetailWithAvailability_marksBookedAndAvailableSlotsInBatch() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        Court court = Court.builder()
                .id(1L)
                .name("Court A1")
                .location("Hanoi")
                .courtType(CourtType.STANDARD)
                .surfaceType(SurfaceType.SYNTHETIC_MAT)
                .pricePerHour(new BigDecimal("120000"))
                .available(true)
                .build();

        TimeSlot slot1 = TimeSlot.builder().id(10L).startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(9, 0)).active(true).build();
        TimeSlot slot2 = TimeSlot.builder().id(11L).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(10, 0)).active(true).build();

        when(courtRepository.findById(1L)).thenReturn(Optional.of(court));
        when(timeSlotRepository.findByActiveTrueOrderByStartTimeAsc()).thenReturn(List.of(slot1, slot2));
        when(bookingRepository.findBookedTimeSlotIds(eq(1L), eq(tomorrow), anyList())).thenReturn(List.of(10L));

        CourtDetailResponse detail = courtService.getCourtDetailWithAvailability(1L, tomorrow);

        assertThat(detail.getTimeSlots()).hasSize(2);
        assertThat(detail.getTimeSlots().get(0).getStatus()).isEqualTo("BOOKED");
        assertThat(detail.getTimeSlots().get(1).getStatus()).isEqualTo("AVAILABLE");
    }

    @Test
    void createTimeSlot_whenStartNotBeforeEnd_throwsBadRequest() {
        TimeSlotRequest invalid = TimeSlotRequest.builder()
                .startTime(LocalTime.of(18, 0))
                .endTime(LocalTime.of(17, 0))
                .build();

        assertThatThrownBy(() -> courtService.createTimeSlot(invalid))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void createTimeSlot_whenOverlapping_throwsConflict() {
        TimeSlotRequest overlapping = TimeSlotRequest.builder()
                .startTime(LocalTime.of(18, 30))
                .endTime(LocalTime.of(19, 30))
                .build();

        when(timeSlotRepository.existsOverlappingSlot(LocalTime.of(18, 30), LocalTime.of(19, 30), null))
                .thenReturn(true);

        assertThatThrownBy(() -> courtService.createTimeSlot(overlapping))
                .isInstanceOf(ConflictException.class);
    }
}
