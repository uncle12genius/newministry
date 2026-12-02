package com.ministry.api.modules.auth.security;

import com.ministry.api.common.exception.TooManyRequestsException;
import com.ministry.api.config.AppProperties;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginRateLimiter {

    private static final int MAX_TRACKED_BUCKETS = 10_000;
    private static final int IP_MULTIPLIER = 4;

    private final int maxAttempts;
    private final long windowSeconds;
    private final long lockoutSeconds;
    private final ConcurrentHashMap<String, AttemptBucket> buckets = new ConcurrentHashMap<>();

    public LoginRateLimiter(AppProperties appProperties) {
        AppProperties.AuthProperties auth = appProperties.auth();
        this.maxAttempts = auth.loginMaxAttempts();
        this.windowSeconds = auth.loginWindowSeconds();
        this.lockoutSeconds = auth.loginLockoutSeconds();
    }

    public void assertAllowed(String clientIp, String identifier) {
        Instant now = Instant.now();
        evictIfNeeded(now);

        String normalizedId = normalize(identifier);
        checkBucket("acct:" + clientIp + ":" + normalizedId, maxAttempts, now);
        checkBucket("ip:" + clientIp, maxAttempts * IP_MULTIPLIER, now);
    }

    public void recordFailure(String clientIp, String identifier) {
        Instant now = Instant.now();
        String normalizedId = normalize(identifier);
        incrementBucket("acct:" + clientIp + ":" + normalizedId, maxAttempts, now);
        incrementBucket("ip:" + clientIp, maxAttempts * IP_MULTIPLIER, now);
    }

    public void reset(String clientIp, String identifier) {
        String normalizedId = normalize(identifier);
        buckets.remove("acct:" + clientIp + ":" + normalizedId);
    }

    private void checkBucket(String key, int threshold, Instant now) {
        AttemptBucket bucket = buckets.get(key);
        if (bucket == null) {
            return;
        }
        synchronized (bucket) {
            if (bucket.lockedUntil != null && bucket.lockedUntil.isAfter(now)) {
                long retryAfter = Math.max(1L, bucket.lockedUntil.getEpochSecond() - now.getEpochSecond());
                throw new TooManyRequestsException(
                        "Too many authentication attempts. Please try again in " + retryAfter + " seconds.",
                        retryAfter
                );
            }
            if (bucket.windowStart.plusSeconds(windowSeconds).isBefore(now)) {
                buckets.remove(key, bucket);
            } else if (bucket.attempts >= threshold) {
                bucket.lockedUntil = now.plusSeconds(lockoutSeconds);
                throw new TooManyRequestsException(
                        "Too many authentication attempts. Please try again in " + lockoutSeconds + " seconds.",
                        lockoutSeconds
                );
            }
        }
    }

    private void incrementBucket(String key, int threshold, Instant now) {
        AttemptBucket bucket = buckets.computeIfAbsent(key, ignored -> new AttemptBucket(now));
        synchronized (bucket) {
            if (bucket.lockedUntil != null && !bucket.lockedUntil.isAfter(now)) {
                bucket.reset(now);
            } else if (bucket.windowStart.plusSeconds(windowSeconds).isBefore(now)) {
                bucket.reset(now);
            }
            bucket.attempts++;
            if (bucket.attempts >= threshold) {
                bucket.lockedUntil = now.plusSeconds(lockoutSeconds);
            }
        }
    }

    private void evictIfNeeded(Instant now) {
        if (buckets.size() < MAX_TRACKED_BUCKETS) {
            return;
        }
        Iterator<Map.Entry<String, AttemptBucket>> iterator = buckets.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, AttemptBucket> entry = iterator.next();
            AttemptBucket b = entry.getValue();
            if (b.isExpired(now, windowSeconds)) {
                iterator.remove();
            }
        }
    }

    private String normalize(String identifier) {
        return identifier == null ? "" : identifier.trim().toLowerCase(Locale.ROOT);
    }

    private static final class AttemptBucket {
        private Instant windowStart;
        private int attempts;
        private Instant lockedUntil;

        private AttemptBucket(Instant now) {
            this.windowStart = now;
            this.attempts = 0;
        }

        private void reset(Instant now) {
            this.windowStart = now;
            this.attempts = 0;
            this.lockedUntil = null;
        }

        private boolean isExpired(Instant now, long windowSeconds) {
            boolean windowExpired = windowStart.plusSeconds(windowSeconds).isBefore(now);
            boolean lockExpired = lockedUntil == null || !lockedUntil.isAfter(now);
            return windowExpired && lockExpired;
        }
    }
}
