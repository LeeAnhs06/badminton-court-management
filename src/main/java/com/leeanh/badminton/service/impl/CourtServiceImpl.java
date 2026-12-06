package com.leeanh.badminton.service.impl;

import com.leeanh.badminton.dto.request.CourtRequest;
import com.leeanh.badminton.dto.request.TimeSlotRequest;
import com.leeanh.badminton.dto.response.*;
import com.leeanh.badminton.entity.Court;
import com.leeanh.badminton.entity.CourtImage;
import com.leeanh.badminton.entity.TimeSlot;
import com.leeanh.badminton.entity.enums.BookingStatus;
import com.leeanh.badminton.entity.enums.CourtType;
import com.leeanh.badminton.entity.enums.SurfaceType;
import com.leeanh.badminton.exception.BadRequestException;
import com.leeanh.badminton.exception.ConflictException;
import com.leeanh.badminton.exception.NotFoundException;
import com.leeanh.badminton.repository.BookingRepository;
import com.leeanh.badminton.repository.CourtRepository;
import com.leeanh.badminton.repository.TimeSlotRepository;
import com.leeanh.badminton.service.CourtService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CourtServiceImpl implements CourtService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "name", "pricePerHour", "createdAt");
    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final CourtRepository courtRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final BookingRepository bookingRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CourtResponse> searchCourts(
            String keyword,
            CourtType courtType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean availableOnly,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        String safeSortField = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "id";
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, safeSortField));

        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<CourtResponse> courts = courtRepository
                .searchCourts(cleanKeyword, courtType, minPrice, maxPrice, availableOnly, pageable)
                .map(this::mapToCourtResponse);

        return PageResponse.from(courts);
    }

    @Override
    @Transactional(readOnly = true)
    public CourtDetailResponse getCourtDetailWithAvailability(Long courtId, LocalDate date) {
        Court court = findCourtOrThrow(courtId);
        LocalDate targetDate = date != null ? date : LocalDate.now();

        List<TimeSlot> activeSlots = timeSlotRepository.findByActiveTrueOrderByStartTimeAsc();
        Set<Long> bookedSlotIds = new HashSet<>(
                bookingRepository.findBookedTimeSlotIds(courtId, targetDate, ACTIVE_BOOKING_STATUSES)
        );

        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        List<TimeSlotAvailabilityResponse> slotResponses = activeSlots.stream()
                .map(slot -> {
                    String status;
                    if (!court.isAvailable()) {
                        status = "UNAVAILABLE";
                    } else if (bookedSlotIds.contains(slot.getId())) {
                        status = "BOOKED";
                    } else if (targetDate.isBefore(today)
                            || (targetDate.isEqual(today) && slot.getStartTime().isBefore(now))) {
                        status = "PAST";
                    } else {
                        status = "AVAILABLE";
                    }

                    return TimeSlotAvailabilityResponse.builder()
                            .timeSlotId(slot.getId())
                            .startTime(slot.getStartTime().format(TIME_FORMATTER))
                            .endTime(slot.getEndTime().format(TIME_FORMATTER))
                            .status(status)
                            .build();
                })
                .toList();

        List<CourtImageResponse> imageResponses = court.getImages().stream()
                .map(img -> CourtImageResponse.builder()
                        .id(img.getId())
                        .imageUrl(img.getImageUrl())
                        .build())
                .toList();

        return CourtDetailResponse.builder()
                .id(court.getId())
                .name(court.getName())
                .location(court.getLocation())
                .description(court.getDescription())
                .courtType(court.getCourtType().name())
                .surfaceType(court.getSurfaceType().name())
                .pricePerHour(court.getPricePerHour())
                .available(court.isAvailable())
                .images(imageResponses)
                .date(targetDate)
                .timeSlots(slotResponses)
                .build();
    }

    @Override
    @Transactional
    public CourtResponse createCourt(CourtRequest request) {
        Court court = Court.builder()
                .name(request.getName().trim())
                .location(request.getLocation().trim())
                .description(request.getDescription())
                .courtType(request.getCourtType() != null ? request.getCourtType() : CourtType.STANDARD)
                .surfaceType(request.getSurfaceType() != null ? request.getSurfaceType() : SurfaceType.SYNTHETIC_MAT)
                .pricePerHour(request.getPricePerHour())
                .available(request.getAvailable() == null || request.getAvailable())
                .build();

        return mapToCourtResponse(courtRepository.save(court));
    }

    @Override
    @Transactional
    public CourtResponse updateCourt(Long courtId, CourtRequest request) {
        Court court = findCourtOrThrow(courtId);
        court.setName(request.getName().trim());
        court.setLocation(request.getLocation().trim());
        court.setDescription(request.getDescription());
        if (request.getCourtType() != null) {
            court.setCourtType(request.getCourtType());
        }
        if (request.getSurfaceType() != null) {
            court.setSurfaceType(request.getSurfaceType());
        }
        court.setPricePerHour(request.getPricePerHour());
        if (request.getAvailable() != null) {
            court.setAvailable(request.getAvailable());
        }

        return mapToCourtResponse(courtRepository.save(court));
    }

    @Override
    @Transactional
    public void deleteCourt(Long courtId) {
        Court court = findCourtOrThrow(courtId);
        if (bookingRepository.existsByCourtId(courtId)) {
            throw new ConflictException("Cannot delete court with existing bookings; mark it unavailable instead");
        }
        courtRepository.delete(court);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TimeSlotResponse> getTimeSlots(boolean activeOnly) {
        List<TimeSlot> slots = activeOnly
                ? timeSlotRepository.findByActiveTrueOrderByStartTimeAsc()
                : timeSlotRepository.findAllByOrderByStartTimeAsc();
        return slots.stream().map(this::mapToTimeSlotResponse).toList();
    }

    @Override
    @Transactional
    public TimeSlotResponse createTimeSlot(TimeSlotRequest request) {
        validateTimeSlotRange(request.getStartTime(), request.getEndTime(), null);

        TimeSlot slot = TimeSlot.builder()
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .active(request.getActive() == null || request.getActive())
                .build();

        return mapToTimeSlotResponse(timeSlotRepository.save(slot));
    }

    @Override
    @Transactional
    public TimeSlotResponse updateTimeSlot(Long id, TimeSlotRequest request) {
        TimeSlot slot = timeSlotRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Time slot not found"));

        validateTimeSlotRange(request.getStartTime(), request.getEndTime(), id);

        slot.setStartTime(request.getStartTime());
        slot.setEndTime(request.getEndTime());
        if (request.getActive() != null) {
            slot.setActive(request.getActive());
        }

        return mapToTimeSlotResponse(timeSlotRepository.save(slot));
    }

    private void validateTimeSlotRange(LocalTime startTime, LocalTime endTime, Long excludeId) {
        if (!startTime.isBefore(endTime)) {
            throw new BadRequestException("Start time must be before end time");
        }
        if (timeSlotRepository.existsOverlappingSlot(startTime, endTime, excludeId)) {
            throw new ConflictException("Time slot overlaps with an existing slot");
        }
    }

    private Court findCourtOrThrow(Long courtId) {
        return courtRepository.findById(courtId)
                .orElseThrow(() -> new NotFoundException("Court not found"));
    }

    private CourtResponse mapToCourtResponse(Court court) {
        List<String> imageUrls = court.getImages().stream()
                .map(CourtImage::getImageUrl)
                .toList();

        return CourtResponse.builder()
                .id(court.getId())
                .name(court.getName())
                .location(court.getLocation())
                .description(court.getDescription())
                .courtType(court.getCourtType().name())
                .surfaceType(court.getSurfaceType().name())
                .pricePerHour(court.getPricePerHour())
                .available(court.isAvailable())
                .imageUrls(imageUrls)
                .build();
    }

    private TimeSlotResponse mapToTimeSlotResponse(TimeSlot slot) {
        return TimeSlotResponse.builder()
                .id(slot.getId())
                .startTime(slot.getStartTime().format(TIME_FORMATTER))
                .endTime(slot.getEndTime().format(TIME_FORMATTER))
                .active(slot.isActive())
                .build();
    }
}
