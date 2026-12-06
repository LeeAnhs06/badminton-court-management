package com.leeanh.badminton.config;

import com.leeanh.badminton.entity.Booking;
import com.leeanh.badminton.entity.Court;
import com.leeanh.badminton.entity.CourtImage;
import com.leeanh.badminton.entity.TimeSlot;
import com.leeanh.badminton.entity.User;
import com.leeanh.badminton.entity.enums.*;
import com.leeanh.badminton.repository.BookingRepository;
import com.leeanh.badminton.repository.CourtRepository;
import com.leeanh.badminton.repository.TimeSlotRepository;
import com.leeanh.badminton.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CourtRepository courtRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        User admin = userRepository.save(User.builder()
                .username("admin")
                .password(passwordEncoder.encode("Admin@123"))
                .fullName("System Administrator")
                .email("admin@smashbook.local")
                .phoneNumber("0901000001")
                .role(Role.ADMIN)
                .enabled(true)
                .build());

        User manager = userRepository.save(User.builder()
                .username("manager")
                .password(passwordEncoder.encode("Manager@123"))
                .fullName("Arena Manager")
                .email("manager@smashbook.local")
                .phoneNumber("0901000002")
                .role(Role.MANAGER)
                .enabled(true)
                .build());

        User customer1 = userRepository.save(User.builder()
                .username("customer")
                .password(passwordEncoder.encode("Customer@123"))
                .fullName("Minh Anh Nguyen")
                .email("customer@smashbook.local")
                .phoneNumber("0901000003")
                .role(Role.CUSTOMER)
                .enabled(true)
                .build());

        User customer2 = userRepository.save(User.builder()
                .username("hoangnam")
                .password(passwordEncoder.encode("Customer@123"))
                .fullName("Hoang Nam Tran")
                .email("hoangnam@smashbook.local")
                .phoneNumber("0901000004")
                .role(Role.CUSTOMER)
                .enabled(true)
                .build());

        Court court1 = buildCourt(
                "Court A1 - Thang Long Arena",
                "128 Xuan Thuy, Cau Giay, Hanoi",
                "BWF-standard synthetic court mat with anti-glare LED lighting and free cold drinking water.",
                CourtType.STANDARD,
                SurfaceType.SYNTHETIC_MAT,
                new BigDecimal("120000.00"),
                "https://images.unsplash.com/photo-1626224583764-f87db24ac4ea?auto=format&fit=crop&w=900&q=80"
        );
        Court court2 = buildCourt(
                "Court A2 - Thang Long Arena",
                "128 Xuan Thuy, Cau Giay, Hanoi",
                "Competition-grade court with high ceiling clearance and locker room access.",
                CourtType.DOUBLE,
                SurfaceType.SYNTHETIC_MAT,
                new BigDecimal("140000.00"),
                "https://images.unsplash.com/photo-1521537634581-0dced2fee2ef?auto=format&fit=crop&w=900&q=80"
        );
        Court court3 = buildCourt(
                "Court VIP-1 - SmashHouse Club",
                "45 Nguyen Chi Thanh, Dong Da, Hanoi",
                "Air-conditioned private VIP court with shock-absorbing hardwood floor and lounge seating.",
                CourtType.VIP,
                SurfaceType.WOOD,
                new BigDecimal("220000.00"),
                "https://images.unsplash.com/photo-1613918108466-292b78a8ef95?auto=format&fit=crop&w=900&q=80"
        );
        Court court4 = buildCourt(
                "Court B1 - My Dinh Sports Hub",
                "18 Le Duc Tho, Nam Tu Liem, Hanoi",
                "Budget-friendly training court ideal for evening practice and club sparring.",
                CourtType.STANDARD,
                SurfaceType.SYNTHETIC_MAT,
                new BigDecimal("100000.00"),
                "https://images.unsplash.com/photo-1599474924187-334a4ae5bd3c?auto=format&fit=crop&w=900&q=80"
        );

        List<Court> savedCourts = courtRepository.saveAll(List.of(court1, court2, court3, court4));
        List<TimeSlot> slots = timeSlotRepository.findByActiveTrueOrderByStartTimeAsc();

        if (!slots.isEmpty() && savedCourts.size() >= 3) {
            LocalDate tomorrow = LocalDate.now().plusDays(1);
            LocalDate nextDay = LocalDate.now().plusDays(2);

            TimeSlot eveningSlot1 = slots.size() > 11 ? slots.get(11) : slots.get(0);
            TimeSlot eveningSlot2 = slots.size() > 12 ? slots.get(12) : slots.get(0);
            TimeSlot morningSlot = slots.size() > 2 ? slots.get(2) : slots.get(0);

            bookingRepository.saveAll(List.of(
                    Booking.builder()
                            .bookingCode("BK-DEMO-1001")
                            .user(customer1)
                            .court(savedCourts.get(0))
                            .bookingDate(tomorrow)
                            .timeSlot(eveningSlot1)
                            .totalPrice(savedCourts.get(0).getPricePerHour())
                            .status(BookingStatus.CONFIRMED)
                            .paymentStatus(PaymentStatus.PAID)
                            .paymentMethod(PaymentMethod.VNPAY)
                            .notes("Need 2 extra shuttlecock tubes")
                            .build(),
                    Booking.builder()
                            .bookingCode("BK-DEMO-1002")
                            .user(customer2)
                            .court(savedCourts.get(2))
                            .bookingDate(tomorrow)
                            .timeSlot(eveningSlot2)
                            .totalPrice(savedCourts.get(2).getPricePerHour())
                            .status(BookingStatus.PENDING)
                            .paymentStatus(PaymentStatus.UNPAID)
                            .notes("Company badminton meetup")
                            .build(),
                    Booking.builder()
                            .bookingCode("BK-DEMO-1003")
                            .user(customer1)
                            .court(savedCourts.get(1))
                            .bookingDate(nextDay)
                            .timeSlot(morningSlot)
                            .totalPrice(savedCourts.get(1).getPricePerHour())
                            .status(BookingStatus.COMPLETED)
                            .paymentStatus(PaymentStatus.PAID)
                            .paymentMethod(PaymentMethod.BANK_TRANSFER)
                            .notes("Morning doubles training")
                            .build()
            ));
        }

        log.info("Demo seed data initialized (users: admin/{}, manager/{}, customer/{})",
                admin.getUsername(), manager.getUsername(), customer1.getUsername());
    }

    private Court buildCourt(
            String name,
            String location,
            String description,
            CourtType courtType,
            SurfaceType surfaceType,
            BigDecimal pricePerHour,
            String imageUrl
    ) {
        Court court = Court.builder()
                .name(name)
                .location(location)
                .description(description)
                .courtType(courtType)
                .surfaceType(surfaceType)
                .pricePerHour(pricePerHour)
                .available(true)
                .build();
        court.getImages().add(CourtImage.builder()
                .imageUrl(imageUrl)
                .court(court)
                .build());
        return court;
    }
}
