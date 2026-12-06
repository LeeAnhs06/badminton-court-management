package com.leeanh.badminton.service;

public interface OtpStoreService {
    void saveOtp(String email, String otp, long ttlMinutes);

    boolean verifyAndConsumeOtp(String email, String otp);
}
