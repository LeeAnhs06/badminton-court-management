package com.leeanh.badminton;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class BadmintonBookingApplication {

    public static void main(String[] args) {
        SpringApplication.run(BadmintonBookingApplication.class, args);
    }
}
