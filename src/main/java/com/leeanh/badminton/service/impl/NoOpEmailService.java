package com.leeanh.badminton.service.impl;

import com.leeanh.badminton.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpEmailService implements EmailService {

    @Override
    public void sendPasswordResetOtp(String toEmail, String otp, long expiryMinutes) {
        log.info("[MAIL DISABLED / DEMO MODE] Password reset OTP for {} is {} (valid {} min)",
                toEmail, otp, expiryMinutes);
    }
}
