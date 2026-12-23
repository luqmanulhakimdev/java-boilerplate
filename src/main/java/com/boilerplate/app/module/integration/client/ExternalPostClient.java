package com.boilerplate.app.module.integration.client;

import com.boilerplate.app.common.exception.AppException;
import com.boilerplate.app.module.integration.dto.ExternalPostDto;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalPostClient {

    private final RestClient externalApiRestClient;

    @Retry(name = "externalApi")
    @CircuitBreaker(name = "externalApi", fallbackMethod = "getPostsFallback")
    public List<ExternalPostDto> getPosts(int limit) {
        List<ExternalPostDto> posts = externalApiRestClient.get()
                .uri("/posts?_limit={limit}", limit)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return posts != null ? posts : List.of();
    }

    @Retry(name = "externalApi")
    @CircuitBreaker(name = "externalApi", fallbackMethod = "getPostByIdFallback")
    public ExternalPostDto getPostById(Long id) {
        ExternalPostDto post = externalApiRestClient.get()
                .uri("/posts/{id}", id)
                .retrieve()
                .body(ExternalPostDto.class);
        if (post == null) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_EMPTY", "External API returned empty response");
        }
        return post;
    }

    private List<ExternalPostDto> getPostsFallback(int limit, Throwable ex) {
        log.warn("External API getPosts fallback triggered: {}", ex.getMessage());
        throw new AppException(HttpStatus.SERVICE_UNAVAILABLE, "EXTERNAL_API_UNAVAILABLE",
                "External post service is temporarily unavailable", ex);
    }

    private ExternalPostDto getPostByIdFallback(Long id, Throwable ex) {
        log.warn("External API getPostById({}) fallback triggered: {}", id, ex.getMessage());
        throw new AppException(HttpStatus.SERVICE_UNAVAILABLE, "EXTERNAL_API_UNAVAILABLE",
                "External post service is temporarily unavailable", ex);
    }
}
