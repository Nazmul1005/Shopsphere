package com.shopsphere.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Bounded single-process throttling; production clusters should use a shared limiter. */
public final class LoginAttemptLimiter {
    public static final int MAX_ATTEMPTS = 5;
    public static final int WINDOW_SECONDS = 15 * 60;
    private static final int MAX_BUCKETS = 10_000;
    private static final long WINDOW_NANOS = Duration.ofSeconds(WINDOW_SECONDS).toNanos();
    private static final LoginAttemptLimiter SHARED = new LoginAttemptLimiter(System::nanoTime);
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final LongSupplier clock;
    private long saturatedUntil;

    public LoginAttemptLimiter(LongSupplier clock) { this.clock = clock; }
    public static LoginAttemptLimiter shared() { return SHARED; }

    /** Counts a POST attempt before password verification, preventing cheap hash-bypass attempts. */
    public synchronized Decision acquire(String remoteAddress, String email) {
        long now = clock.getAsLong();
        String key = key(remoteAddress, email);
        Window window = windows.get(key);
        if (window == null) {
            if (windows.size() >= MAX_BUCKETS) {
                if (now < saturatedUntil) return new Decision(false, secondsRemaining(saturatedUntil, now));
                windows.entrySet().removeIf(entry -> expired(now, entry.getValue().startedAt));
                if (windows.size() >= MAX_BUCKETS) {
                    saturatedUntil = windows.values().stream().mapToLong(value -> value.startedAt + WINDOW_NANOS).min().orElse(now + WINDOW_NANOS);
                    return new Decision(false, secondsRemaining(saturatedUntil, now));
                }
                saturatedUntil = 0;
            }
            windows.put(key, new Window(now, 1));
            return new Decision(true, 0);
        }
        synchronized (window) {
            if (expired(now, window.startedAt)) {
                window.startedAt = now;
                window.attempts = 1;
                return new Decision(true, 0);
            }
            if (window.attempts >= MAX_ATTEMPTS)
                return new Decision(false, secondsRemaining(window.startedAt + WINDOW_NANOS, now));
            window.attempts++;
            return new Decision(true, 0);
        }
    }

    public synchronized void succeeded(String remoteAddress, String email) {
        windows.remove(key(remoteAddress, email));
    }

    public synchronized int bucketCount() { return windows.size(); }

    private String key(String address, String email) {
        String normalizedEmail = email == null ? "" : email.length() > 254 ? "<invalid-email>" : email.strip().toLowerCase(Locale.ROOT);
        String input = (address == null ? "" : address) + '\0' + normalizedEmail;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
    private boolean expired(long now, long startedAt) { return now - startedAt >= WINDOW_NANOS; }
    private int secondsRemaining(long endsAt, long now) {
        long remaining = Math.max(1, endsAt - now);
        return (int)Math.min(Integer.MAX_VALUE, (remaining + 999_999_999L) / 1_000_000_000L);
    }
    private static final class Window {
        long startedAt;
        int attempts;
        Window(long startedAt, int attempts) { this.startedAt = startedAt; this.attempts = attempts; }
    }
    public record Decision(boolean allowed, int retryAfterSeconds) {}
}
