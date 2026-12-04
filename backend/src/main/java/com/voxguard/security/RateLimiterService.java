package com.voxguard.security;

import com.voxguard.config.VoxGuardProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RateLimiterService {

    private final VoxGuardProperties properties;
    private final StringRedisTemplate redisTemplate;
    private final Map<String, WindowCounter> localCounters = new ConcurrentHashMap<>();

    public RateLimiterService(VoxGuardProperties properties,
                              @Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.properties = properties;
        this.redisTemplate = redisTemplate;
    }

    public RateLimitResult tryAcquire(String clientKey) {
        int limit = properties.getIngestion().getRateLimitPerMinute();
        long currentMinute = Instant.now().getEpochSecond() / 60;
        long secondsRemaining = 60 - (Instant.now().getEpochSecond() % 60);

        if (redisTemplate != null) {
            try {
                String key = "voxguard:ratelimit:" + clientKey + ":" + currentMinute;
                Long count = redisTemplate.opsForValue().increment(key);
                if (count != null && count == 1L) {
                    redisTemplate.expire(key, Duration.ofSeconds(65));
                }
                long current = count != null ? count : 1L;
                boolean allowed = current <= limit;
                long remaining = Math.max(0L, limit - current);
                return new RateLimitResult(allowed, limit, remaining, secondsRemaining);
            } catch (Exception ignored) {
                // Fall back to local sliding window if Redis is transiently unreachable
            }
        }

        WindowCounter counter = localCounters.compute(clientKey, (k, existing) -> {
            if (existing == null || existing.minuteEpoch != currentMinute) {
                return new WindowCounter(currentMinute);
            }
            return existing;
        });
        int current = counter.count.incrementAndGet();
        boolean allowed = current <= limit;
        long remaining = Math.max(0L, limit - current);
        return new RateLimitResult(allowed, limit, remaining, secondsRemaining);
    }

    public record RateLimitResult(boolean allowed, int limit, long remaining, long retryAfterSeconds) {
    }

    private static final class WindowCounter {
        final long minuteEpoch;
        final AtomicInteger count = new AtomicInteger(0);

        WindowCounter(long minuteEpoch) {
            this.minuteEpoch = minuteEpoch;
        }
    }
}
