package com.boilerplate.app.module.product.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductEvent(
        String eventType,
        UUID productId,
        String sku,
        String name,
        BigDecimal price,
        Instant occurredAt
) {
    public static final String CREATED = "PRODUCT_CREATED";
    public static final String UPDATED = "PRODUCT_UPDATED";
    public static final String DELETED = "PRODUCT_DELETED";
}
