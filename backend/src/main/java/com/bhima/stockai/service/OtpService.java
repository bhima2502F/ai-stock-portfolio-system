package com.bhima.stockai.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int OTP_TTL_SECONDS = 300;
    private static final int MAX_ATTEMPTS = 5;

    private static final class OtpEntry {
        final String code;
        final Instant expiresAt;
        int attemptsLeft;

        OtpEntry(String code, Instant expiresAt, int attemptsLeft) {
            this.code = code;
            this.expiresAt = expiresAt;
            this.attemptsLeft = attemptsLeft;
        }
    }

    private final Map<String, OtpEntry> store = new ConcurrentHashMap<>();

    public String issueOtp(String rawEmail) {
        return issueOtp("REGISTER", rawEmail);
    }

    public String issueOtp(String purpose, String rawEmail) {
        String key = buildKey(purpose, rawEmail);
        String email = normalize(rawEmail);
        String code = String.valueOf(1000 + RANDOM.nextInt(9000));
        store.put(key, new OtpEntry(code, Instant.now().plusSeconds(OTP_TTL_SECONDS), MAX_ATTEMPTS));
        log.info("[OTP] {} 4-digit verification code for {}: {}", purpose, email, code);
        return code;
    }

    public int getTtlSeconds() {
        return OTP_TTL_SECONDS;
    }

    public void verifyAndConsume(String rawEmail, String rawOtp) {
        verifyAndConsume("REGISTER", rawEmail, rawOtp);
    }

    public void verifyAndConsume(String purpose, String rawEmail, String rawOtp) {
        String key = buildKey(purpose, rawEmail);
        String otp = rawOtp == null ? "" : rawOtp.trim();
        if (otp.isEmpty()) {
            throw new IllegalArgumentException("Please enter the 4-digit OTP sent to your email");
        }

        OtpEntry entry = store.get(key);
        if (entry == null) {
            throw new IllegalArgumentException("No active OTP found. Please click Send OTP first");
        }
        if (Instant.now().isAfter(entry.expiresAt)) {
            store.remove(key);
            throw new IllegalArgumentException("OTP has expired. Please request a new 4-digit OTP");
        }

        boolean matches = MessageDigest.isEqual(
            entry.code.getBytes(StandardCharsets.UTF_8),
            otp.getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            entry.attemptsLeft -= 1;
            if (entry.attemptsLeft <= 0) {
                store.remove(key);
                throw new IllegalArgumentException("Too many invalid OTP attempts. Please request a new OTP");
            }
            throw new IllegalArgumentException("Invalid 4-digit OTP");
        }

        store.remove(key);
    }

    private static String buildKey(String purpose, String email) {
        String cleanPurpose = purpose == null ? "REGISTER" : purpose.trim().toUpperCase(Locale.ROOT);
        return cleanPurpose + ":" + normalize(email);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
