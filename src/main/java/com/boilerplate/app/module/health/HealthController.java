package com.boilerplate.app.module.health;

import com.boilerplate.app.common.constant.AppConstants;
import com.boilerplate.app.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping(AppConstants.API_V1)
@Tag(name = "Health", description = "Service health and liveness endpoints")
public class HealthController {

    @Value("${spring.application.name:java-boilerplate}")
    private String appName;

    @Value("${app.api.version:v1}")
    private String apiVersion;

    @GetMapping("/ping")
    @Operation(summary = "Simple ping endpoint")
    public ResponseEntity<ApiResponse<String>> ping() {
        return ResponseEntity.ok(ApiResponse.ok("pong"));
    }

    @GetMapping("/health")
    @Operation(summary = "Application health summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "status", "UP",
                "service", appName,
                "apiVersion", apiVersion,
                "timestamp", Instant.now().toString()
        )));
    }
}
