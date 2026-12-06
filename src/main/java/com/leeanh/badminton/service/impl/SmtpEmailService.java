package com.leeanh.badminton.service.impl;

import com.leeanh.badminton.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;

    @Override
    public void sendPasswordResetOtp(String toEmail, String otp, long expiryMinutes) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Badminton Booking API - Password Reset OTP");
        message.setText("Your OTP code to reset your password is: " + otp
                + "\nThis code will expire in " + expiryMinutes + " minutes.");
        mailSender.send(message);
        log.info("Password reset OTP email dispatched to {}", toEmail);
    }
}
