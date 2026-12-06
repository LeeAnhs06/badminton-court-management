package com.leeanh.badminton.service;

public interface EmailService {
    void sendPasswordResetOtp(String toEmail, String otp, long expiryMinutes);
}
