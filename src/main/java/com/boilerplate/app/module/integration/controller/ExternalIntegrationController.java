package com.boilerplate.app.module.integration.controller;

import com.boilerplate.app.common.constant.AppConstants;
import com.boilerplate.app.common.dto.ApiResponse;
import com.boilerplate.app.module.integration.client.ExternalPostClient;
import com.boilerplate.app.module.integration.dto.ExternalPostDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1 + "/integrations/posts")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "External API Integration", description = "Resilient external REST API integration using RestClient + Resilience4j")
public class ExternalIntegrationController {

    private final ExternalPostClient externalPostClient;

    @GetMapping
    @Operation(summary = "Fetch posts from external API with retry and circuit breaker")
    public ResponseEntity<ApiResponse<List<ExternalPostDto>>> getPosts(
            @RequestParam(defaultValue = "5") int limit
    ) {
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        return ResponseEntity.ok(ApiResponse.ok(externalPostClient.getPosts(safeLimit)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch a single post by ID from external API")
    public ResponseEntity<ApiResponse<ExternalPostDto>> getPostById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(externalPostClient.getPostById(id)));
    }
}
