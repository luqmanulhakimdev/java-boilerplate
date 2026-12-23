package com.boilerplate.app.middleware;

import com.boilerplate.app.common.constant.HeaderConstants;
import com.boilerplate.app.common.exception.BadRequestException;
import com.boilerplate.app.common.helper.CryptoHelper;
import com.boilerplate.app.common.helper.JsonHelper;
import com.boilerplate.app.observability.AppMetrics;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Aspect
@Component
public class IdempotencyAspect {

    private static final String REPLAYED_HEADER = "X-Idempotency-Replayed";

    private final JsonHelper jsonHelper;
    private final AppMetrics appMetrics;
    private final StringRedisTemplate redisTemplate;

    private final Map<String, LocalCachedEntry> localCache = new ConcurrentHashMap<>();

    public IdempotencyAspect(JsonHelper jsonHelper,
                             AppMetrics appMetrics,
                             @Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.jsonHelper = jsonHelper;
        this.appMetrics = appMetrics;
        this.redisTemplate = redisTemplate;
    }

    @Around("@annotation(idempotent)")
    public Object handleIdempotency(ProceedingJoinPoint joinPoint, Idempotent idempotent) throws Throwable {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return joinPoint.proceed();
        }

        HttpServletRequest request = attrs.getRequest();
        String idempotencyKey = request.getHeader(HeaderConstants.IDEMPOTENCY_KEY);

        if (!StringUtils.hasText(idempotencyKey)) {
            if (idempotent.required()) {
                throw new BadRequestException("Missing required header: " + HeaderConstants.IDEMPOTENCY_KEY);
            }
            return joinPoint.proceed();
        }

        String storageKey = "idempotency:" + CryptoHelper.sha256Hex(
                request.getMethod() + ":" + request.getRequestURI() + ":" + idempotencyKey
        );

        CachedIdempotentResponse cached = getCachedResponse(storageKey);
        if (cached != null) {
            log.info("Replaying idempotent response for key={} uri={}", idempotencyKey, request.getRequestURI());
            appMetrics.incrementIdempotencyReplay();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set(REPLAYED_HEADER, "true");
            return ResponseEntity.status(cached.status()).headers(headers).body(cached.body());
        }

        Object result = joinPoint.proceed();

        if (result instanceof ResponseEntity<?> responseEntity && responseEntity.getStatusCode().is2xxSuccessful()) {
            String serializedBody = jsonHelper.toJson(responseEntity.getBody());
            CachedIdempotentResponse entry = new CachedIdempotentResponse(
                    responseEntity.getStatusCode().value(),
                    serializedBody
            );
            storeCachedResponse(storageKey, entry, idempotent.ttlSeconds());
        }

        return result;
    }

    private CachedIdempotentResponse getCachedResponse(String key) {
        if (redisTemplate != null) {
            try {
                String raw = redisTemplate.opsForValue().get(key);
                if (raw != null) {
                    return jsonHelper.fromJson(raw, CachedIdempotentResponse.class);
                }
            } catch (Exception ex) {
                log.debug("Redis unavailable for idempotency lookup, checking local fallback: {}", ex.getMessage());
            }
        }

        LocalCachedEntry local = localCache.get(key);
        if (local != null) {
            if (local.expiresAt().isAfter(Instant.now())) {
                return local.response();
            }
            localCache.remove(key);
        }
        return null;
    }

    private void storeCachedResponse(String key, CachedIdempotentResponse response, long ttlSeconds) {
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(key, jsonHelper.toJson(response), Duration.ofSeconds(ttlSeconds));
                return;
            } catch (Exception ex) {
                log.debug("Redis unavailable for idempotency store, using local fallback: {}", ex.getMessage());
            }
        }
        localCache.put(key, new LocalCachedEntry(response, Instant.now().plusSeconds(ttlSeconds)));
    }

    public record CachedIdempotentResponse(int status, String body) {}

    private record LocalCachedEntry(CachedIdempotentResponse response, Instant expiresAt) {}
}
