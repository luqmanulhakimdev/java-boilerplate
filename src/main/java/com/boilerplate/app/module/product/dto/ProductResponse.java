package com.boilerplate.app.module.product.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String sku,
        String name,
        String description,
        BigDecimal price,
        int stock,
        String category,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {}
