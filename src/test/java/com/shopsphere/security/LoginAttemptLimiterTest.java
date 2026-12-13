package com.shopsphere.security;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptLimiterTest {
    @Test void appliesBoundedWindowPerClientAndNormalizedAccount() {
        var now=new AtomicLong(1_000_000_000L);var limiter=new LoginAttemptLimiter(now::get);
        for(int i=0;i<LoginAttemptLimiter.MAX_ATTEMPTS;i++)assertTrue(limiter.acquire("127.0.0.1"," Shopper@Example.test ").allowed());
        var blocked=limiter.acquire("127.0.0.1","shopper@example.test");
        assertFalse(blocked.allowed());assertEquals(900,blocked.retryAfterSeconds());
        assertTrue(limiter.acquire("127.0.0.2","shopper@example.test").allowed());
        assertTrue(limiter.acquire("127.0.0.1","other@example.test").allowed());
        assertEquals(3,limiter.bucketCount());
    }
    @Test void successClearsOnlyThatNormalizedClientAccountBucket() {
        var now=new AtomicLong(0);var limiter=new LoginAttemptLimiter(now::get);
        for(int i=0;i<LoginAttemptLimiter.MAX_ATTEMPTS;i++)limiter.acquire("ip","a@example.test");
        for(int i=0;i<LoginAttemptLimiter.MAX_ATTEMPTS;i++)limiter.acquire("ip","b@example.test");limiter.succeeded("ip"," A@Example.Test ");
        assertTrue(limiter.acquire("ip","a@example.test").allowed());
        assertFalse(limiter.acquire("ip","b@example.test").allowed());
    }
    @Test void windowExpiresAndRetryHeaderNeverFallsBelowOneSecond() {
        var now=new AtomicLong(0);var limiter=new LoginAttemptLimiter(now::get);
        for(int i=0;i<LoginAttemptLimiter.MAX_ATTEMPTS;i++)limiter.acquire("ip","a@example.test");
        now.set(899_100_000_000L);
        assertEquals(1,limiter.acquire("ip","a@example.test").retryAfterSeconds());
        now.set(900_000_000_000L);
        assertTrue(limiter.acquire("ip","a@example.test").allowed());
    }
    @Test void bucketStorageHasAHardBoundAndReclaimsExpiredEntries() {
        var now=new AtomicLong(0);var limiter=new LoginAttemptLimiter(now::get);
        for(int i=0;i<10_000;i++)assertTrue(limiter.acquire("ip","user"+i+"@example.test").allowed());
        assertEquals(10_000,limiter.bucketCount());
        assertFalse(limiter.acquire("ip","new@example.test").allowed());
        now.set(900_000_000_000L);
        assertTrue(limiter.acquire("ip","new@example.test").allowed());
        assertEquals(1,limiter.bucketCount());
    }
}
