package com.boilerplate.app.module.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @Size(max = 160, message = "Product name must be at most 160 characters")
        String name,

        String description,

        @DecimalMin(value = "0.00", message = "Price must be zero or positive")
        BigDecimal price,

        @Min(value = 0, message = "Stock must be zero or positive")
        Integer stock,

        @Size(max = 80, message = "Category must be at most 80 characters")
        String category,

        Boolean active
) {}
