package com.rozgar.backend.auth.service;

import com.rozgar.backend.auth.dto.PendingRegistration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;

@Service
@RequiredArgsConstructor
@Getter
public class OtpService {

    public static final int MAX_VERIFY_ATTEMPTS = 5;

    private final RedisTemplate<String, Object> redisTemplate;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${rozgar.otp.expiry-minutes}")
    private long expiryMinutes;

    @Value("${rozgar.otp.resend-cooldown-seconds}")
    private long resendCooldownSeconds;

    public String generateOtp() {
        return String.valueOf(100000 + RANDOM.nextInt(900000));
    }

    public void storePendingRegistration(String email, String otp, PendingRegistration data) {
        Duration ttl = Duration.ofMinutes(expiryMinutes);
        redisTemplate.opsForValue().set(otpKey(email), otp, ttl);
        redisTemplate.opsForValue().set(pendingKey(email), data, ttl);
        redisTemplate.delete(attemptsKey(email));   // new code = fresh attempts
    }

    public PendingRegistration getPending(String email) {
        Object obj = redisTemplate.opsForValue().get(pendingKey(email));
        return (obj instanceof PendingRegistration pr) ? pr : null;
    }

    /** Each call counts as an attempt; after 5 wrong tries the code is destroyed. */
    public boolean verifyOtp(String email, String otp) {
        Object stored = redisTemplate.opsForValue().get(otpKey(email));
        if (stored == null) return false;

        Long attempts = redisTemplate.opsForValue().increment(attemptsKey(email));
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(attemptsKey(email), Duration.ofMinutes(expiryMinutes));
        }
        if (attempts != null && attempts > MAX_VERIFY_ATTEMPTS) {
            clear(email);
            return false;
        }

        boolean match = MessageDigest.isEqual(
                stored.toString().getBytes(StandardCharsets.UTF_8),
                otp.getBytes(StandardCharsets.UTF_8));

        if (!match && attempts != null && attempts >= MAX_VERIFY_ATTEMPTS) clear(email);
        return match;
    }

    public void clear(String email) {
        redisTemplate.delete(otpKey(email));
        redisTemplate.delete(pendingKey(email));
        redisTemplate.delete(attemptsKey(email));
    }

    public boolean isOnCooldown(String email) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(cooldownKey(email)));
    }

    public void setCooldown(String email) {
        redisTemplate.opsForValue().set(cooldownKey(email), "1", Duration.ofSeconds(resendCooldownSeconds));
    }

    private String otpKey(String email)      { return "otp:register:code:" + email; }
    private String pendingKey(String email)  { return "otp:register:pending:" + email; }
    private String cooldownKey(String email) { return "otp:register:cooldown:" + email; }
    private String attemptsKey(String email) { return "otp:register:attempts:" + email; }
}