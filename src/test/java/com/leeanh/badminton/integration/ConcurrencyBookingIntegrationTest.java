package com.leeanh.badminton.integration;

import com.leeanh.badminton.dto.request.BookingRequest;
import com.leeanh.badminton.entity.User;
import com.leeanh.badminton.exception.ConflictException;
import com.leeanh.badminton.repository.UserRepository;
import com.leeanh.badminton.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyBookingIntegrationTest {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void concurrentBookingsForSameSlot_allowExactlyOneWinner() throws Exception {
        User customer = userRepository.findByUsername("customer").orElseThrow();
        LocalDate targetDate = LocalDate.now().plusDays(10);
        Long courtId = 1L;
        Long timeSlotId = 4L;

        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                try {
                    bookingService.createBooking(customer.getId(), BookingRequest.builder()
                            .courtId(courtId)
                            .bookingDate(targetDate)
                            .timeSlotId(timeSlotId)
                            .notes("Concurrency test")
                            .build());
                    successCount.incrementAndGet();
                } catch (ConflictException ex) {
                    conflictCount.incrementAndGet();
                }
                return null;
            }));
        }

        readyLatch.await(10, TimeUnit.SECONDS);
        startLatch.countDown();

        for (Future<?> future : futures) {
            future.get(15, TimeUnit.SECONDS);
        }
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(threadCount - 1);
    }
}
