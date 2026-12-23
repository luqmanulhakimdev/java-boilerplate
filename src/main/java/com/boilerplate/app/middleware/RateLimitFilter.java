package com.boilerplate.app.middleware;

import com.boilerplate.app.common.constant.HeaderConstants;
import com.boilerplate.app.common.dto.ErrorResponse;
import com.boilerplate.app.common.helper.JsonHelper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 3)
public class RateLimitFilter extends OncePerRequestFilter {

    private final JsonHelper jsonHelper;
    private final StringRedisTemplate redisTemplate;

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${app.rate-limit.requests-per-minute:100}")
    private long requestsPerMinute;

    private final Map<String, LocalWindow> localBuckets = new ConcurrentHashMap<>();

    public RateLimitFilter(JsonHelper jsonHelper,
                           @Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.jsonHelper = jsonHelper;
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String uri = request.getRequestURI();
        return uri.startsWith("/actuator") || uri.startsWith("/swagger-ui") || uri.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String clientKey = resolveClientKey(request);
        long currentCount = incrementCounter(clientKey);
        long remaining = Math.max(0, requestsPerMinute - currentCount);

        response.setHeader(HeaderConstants.RATE_LIMIT_LIMIT, String.valueOf(requestsPerMinute));
        response.setHeader(HeaderConstants.RATE_LIMIT_REMAINING, String.valueOf(remaining));

        if (currentCount > requestsPerMinute) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ErrorResponse body = ErrorResponse.of(
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    "TOO_MANY_REQUESTS",
                    "Rate limit exceeded. Please retry after a minute.",
                    request.getRequestURI(),
                    MDC.get(HeaderConstants.MDC_CORRELATION_ID)
            );
            response.getWriter().write(jsonHelper.toJson(body));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private long incrementCounter(String clientKey) {
        long minuteBucket = Instant.now().getEpochSecond() / 60;
        String key = "ratelimit:" + clientKey + ":" + minuteBucket;

        if (redisTemplate != null) {
            try {
                Long count = redisTemplate.opsForValue().increment(key);
                if (count != null && count == 1L) {
                    redisTemplate.expire(key, Duration.ofSeconds(65));
                }
                if (count != null) {
                    return count;
                }
            } catch (Exception ex) {
                log.debug("Redis unavailable for rate limiting, falling back to local bucket: {}", ex.getMessage());
            }
        }

        LocalWindow window = localBuckets.compute(clientKey, (k, existing) -> {
            if (existing == null || existing.minuteBucket != minuteBucket) {
                return new LocalWindow(minuteBucket, new AtomicLong(1));
            }
            existing.counter.incrementAndGet();
            return existing;
        });
        return window.counter.get();
    }

    private String resolveClientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private record LocalWindow(long minuteBucket, AtomicLong counter) {}
}
