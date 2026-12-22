package com.innodaredevil.dbbridge.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Bounded per-client fixed-window rate limiter for API routes.
 */
@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {
    private static final int MAX_TRACKED_KEYS = 4096;

    private final boolean enabled;
    private final int maxRequests;
    private final long windowMillis;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public ApiRateLimitFilter(
        @Value("${dbbridge.rate-limit.enabled:true}") boolean enabled,
        @Value("${dbbridge.rate-limit.max-requests:120}") int maxRequests,
        @Value("${dbbridge.rate-limit.window-seconds:60}") long windowSeconds
    ) {
        this.enabled = enabled;
        this.maxRequests = Math.max(1, maxRequests);
        this.windowMillis = Math.max(1L, windowSeconds) * 1000L;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !enabled || path == null || !path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String key = resolveClientKey(request);
        long now = Instant.now().toEpochMilli();
        evictIfNeeded(now);
        WindowCounter counter = counters.compute(key, (k, existing) -> {
            if (existing == null || now - existing.windowStart >= windowMillis) {
                return new WindowCounter(now, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        int current = counter.count.get();
        int remaining = Math.max(0, maxRequests - current);
        response.setHeader("X-RateLimit-Limit", String.valueOf(maxRequests));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));
        if (current > maxRequests) {
            long retryAfterSeconds = Math.max(1L,
                (windowMillis - (now - counter.windowStart) + 999L) / 1000L);
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            response.setStatus(429);
            response.setContentType("application/json");
            response.getWriter().write(
                "{\"error\":\"Too many requests. Retry later.\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private String resolveClientKey(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        return remote == null || remote.isBlank() ? "unknown" : remote;
    }

    private void evictIfNeeded(long now) {
        if (counters.size() < MAX_TRACKED_KEYS) {
            return;
        }
        counters.entrySet().removeIf(entry ->
            now - entry.getValue().windowStart >= windowMillis);
        if (counters.size() >= MAX_TRACKED_KEYS) {
            counters.entrySet().stream()
                .min(java.util.Comparator.comparingLong(e -> e.getValue().windowStart))
                .ifPresent(oldest -> counters.remove(oldest.getKey()));
        }
    }

    private record WindowCounter(long windowStart, AtomicInteger count) {
    }
}
