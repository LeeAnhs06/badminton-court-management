package com.leeanh.badminton.service.impl;

import com.leeanh.badminton.service.OtpStoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisOtpStoreService implements OtpStoreService {

    private static final String PREFIX = "auth:otp:";

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public void saveOtp(String email, String otp, long ttlMinutes) {
        stringRedisTemplate.opsForValue().set(PREFIX + email.toLowerCase(), otp, ttlMinutes, TimeUnit.MINUTES);
    }

    @Override
    public boolean verifyAndConsumeOtp(String email, String otp) {
        String key = PREFIX + email.toLowerCase();
        String storedOtp = stringRedisTemplate.opsForValue().get(key);
        if (storedOtp != null && storedOtp.equals(otp)) {
            stringRedisTemplate.delete(key);
            return true;
        }
        return false;
    }
}
