package com.leeanh.badminton.service.impl;

import com.leeanh.badminton.service.OtpStoreService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryOtpStoreService implements OtpStoreService {

    private record OtpEntry(String otp, long expiresAtMillis) {}

    private final Map<String, OtpEntry> store = new ConcurrentHashMap<>();

    @Override
    public void saveOtp(String email, String otp, long ttlMinutes) {
        long expiresAt = System.currentTimeMillis() + ttlMinutes * 60_000L;
        store.put(email.toLowerCase(), new OtpEntry(otp, expiresAt));
    }

    @Override
    public boolean verifyAndConsumeOtp(String email, String otp) {
        String key = email.toLowerCase();
        OtpEntry entry = store.get(key);
        if (entry == null) {
            return false;
        }
        if (System.currentTimeMillis() > entry.expiresAtMillis()) {
            store.remove(key);
            return false;
        }
        if (entry.otp().equals(otp)) {
            store.remove(key);
            return true;
        }
        return false;
    }
}
