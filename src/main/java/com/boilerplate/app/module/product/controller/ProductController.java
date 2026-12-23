package com.boilerplate.app.module.product.controller;

import com.boilerplate.app.common.constant.AppConstants;
import com.boilerplate.app.common.dto.ApiResponse;
import com.boilerplate.app.common.dto.PageResponse;
import com.boilerplate.app.middleware.Idempotent;
import com.boilerplate.app.module.product.dto.CreateProductRequest;
import com.boilerplate.app.module.product.dto.ProductResponse;
import com.boilerplate.app.module.product.dto.UpdateProductRequest;
import com.boilerplate.app.module.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(AppConstants.API_V1 + "/products")
@RequiredArgsConstructor
@Tag(name = "Products", description = "CRUD endpoints for managing products with Redis caching, Kafka events, and Idempotency")
public class ProductController {

    private final ProductService productService;

    @GetMapping
    @Operation(summary = "List products with pagination, sorting, and filtering")
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = AppConstants.DEFAULT_SORT_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.DEFAULT_SORT_DIRECTION) String sortDir
    ) {
        int safeSize = Math.min(Math.max(size, 1), AppConstants.MAX_PAGE_SIZE);
        Sort sort = "asc".equalsIgnoreCase(sortDir)
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize, sort);

        return ResponseEntity.ok(ApiResponse.ok(productService.list(category, keyword, pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get product by ID (cached in Redis)")
    public ResponseEntity<ApiResponse<ProductResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(productService.getById(id)));
    }

    @PostMapping
    @Idempotent
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a new product (supports optional Idempotency-Key header)")
    public ResponseEntity<ApiResponse<ProductResponse>> create(
            @Parameter(description = "Optional idempotency key to prevent duplicate creation")
            @Valid @RequestBody CreateProductRequest request
    ) {
        ProductResponse created = productService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Product created successfully", created));
    }

    @PatchMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Partially update an existing product")
    public ResponseEntity<ApiResponse<ProductResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateProductRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Product updated successfully", productService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Soft delete a product")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        productService.delete(id);
        return ResponseEntity.ok(ApiResponse.okMessage("Product deleted successfully"));
    }
}
