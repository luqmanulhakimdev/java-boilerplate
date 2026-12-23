package com.boilerplate.app.module.product.service;

import com.boilerplate.app.common.constant.AppConstants;
import com.boilerplate.app.common.dto.PageResponse;
import com.boilerplate.app.common.exception.ConflictException;
import com.boilerplate.app.common.exception.ResourceNotFoundException;
import com.boilerplate.app.common.helper.StringHelper;
import com.boilerplate.app.messaging.EventPublisher;
import com.boilerplate.app.messaging.KafkaTopics;
import com.boilerplate.app.module.product.dto.CreateProductRequest;
import com.boilerplate.app.module.product.dto.ProductResponse;
import com.boilerplate.app.module.product.dto.UpdateProductRequest;
import com.boilerplate.app.module.product.entity.Product;
import com.boilerplate.app.module.product.event.ProductEvent;
import com.boilerplate.app.module.product.mapper.ProductMapper;
import com.boilerplate.app.module.product.repository.ProductRepository;
import com.boilerplate.app.observability.AppMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final EventPublisher eventPublisher;
    private final AppMetrics appMetrics;

    @Transactional
    @CachePut(value = AppConstants.CACHE_PRODUCTS, key = "#result.id()")
    public ProductResponse create(CreateProductRequest request) {
        String normalizedSku = request.sku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCaseAndDeletedAtIsNull(normalizedSku)) {
            throw new ConflictException("Product with SKU '" + normalizedSku + "' already exists");
        }

        Product product = Product.builder()
                .sku(normalizedSku)
                .name(request.name().trim())
                .description(StringHelper.trimToNull(request.description()))
                .price(request.price())
                .stock(request.stock())
                .category(StringHelper.trimToNull(request.category()))
                .active(true)
                .build();

        Product saved = productRepository.save(product);
        ProductResponse response = productMapper.toResponse(saved);

        appMetrics.incrementProductOperation("create");
        publishProductEvent(ProductEvent.CREATED, saved);
        log.info("Created product id={} sku={}", saved.getId(), saved.getSku());

        return response;
    }

    @Transactional(readOnly = true)
    @Cacheable(value = AppConstants.CACHE_PRODUCTS, key = "#id")
    public ProductResponse getById(UUID id) {
        Product product = productRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
        appMetrics.incrementProductOperation("read");
        return productMapper.toResponse(product);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(String category, String keyword, Pageable pageable) {
        Page<ProductResponse> page = productRepository
                .searchActive(StringHelper.trimToNull(category), StringHelper.trimToNull(keyword), pageable)
                .map(productMapper::toResponse);
        appMetrics.incrementProductOperation("list");
        return PageResponse.from(page);
    }

    @Transactional
    @CachePut(value = AppConstants.CACHE_PRODUCTS, key = "#id")
    public ProductResponse update(UUID id, UpdateProductRequest request) {
        Product product = productRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));

        if (request.name() != null && !request.name().isBlank()) {
            product.setName(request.name().trim());
        }
        if (request.description() != null) {
            product.setDescription(StringHelper.trimToNull(request.description()));
        }
        if (request.price() != null) {
            product.setPrice(request.price());
        }
        if (request.stock() != null) {
            product.setStock(request.stock());
        }
        if (request.category() != null) {
            product.setCategory(StringHelper.trimToNull(request.category()));
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }

        Product updated = productRepository.save(product);
        appMetrics.incrementProductOperation("update");
        publishProductEvent(ProductEvent.UPDATED, updated);
        log.info("Updated product id={} sku={}", updated.getId(), updated.getSku());

        return productMapper.toResponse(updated);
    }

    @Transactional
    @CacheEvict(value = AppConstants.CACHE_PRODUCTS, key = "#id")
    public void delete(UUID id) {
        Product product = productRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));

        product.softDelete();
        product.setActive(false);
        productRepository.save(product);

        appMetrics.incrementProductOperation("delete");
        publishProductEvent(ProductEvent.DELETED, product);
        log.info("Soft-deleted product id={} sku={}", product.getId(), product.getSku());
    }

    private void publishProductEvent(String eventType, Product product) {
        ProductEvent event = new ProductEvent(
                eventType,
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getPrice(),
                Instant.now()
        );
        eventPublisher.publish(KafkaTopics.PRODUCT_EVENTS, product.getId().toString(), event);
    }
}
