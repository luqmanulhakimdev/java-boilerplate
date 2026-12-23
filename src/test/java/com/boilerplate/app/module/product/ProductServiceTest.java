package com.boilerplate.app.module.product;

import com.boilerplate.app.common.exception.ConflictException;
import com.boilerplate.app.common.exception.ResourceNotFoundException;
import com.boilerplate.app.messaging.EventPublisher;
import com.boilerplate.app.messaging.KafkaTopics;
import com.boilerplate.app.module.product.dto.CreateProductRequest;
import com.boilerplate.app.module.product.dto.ProductResponse;
import com.boilerplate.app.module.product.dto.UpdateProductRequest;
import com.boilerplate.app.module.product.entity.Product;
import com.boilerplate.app.module.product.mapper.ProductMapper;
import com.boilerplate.app.module.product.repository.ProductRepository;
import com.boilerplate.app.module.product.service.ProductService;
import com.boilerplate.app.observability.AppMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private AppMetrics appMetrics;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, new ProductMapper(), eventPublisher, appMetrics);
    }

    @Test
    void createShouldPersistProductAndPublishEvent() {
        CreateProductRequest request = new CreateProductRequest(
                "sku-001", "Mechanical Keyboard", "Tactile switches", new BigDecimal("149.99"), 25, "electronics"
        );
        when(productRepository.existsBySkuIgnoreCaseAndDeletedAtIsNull("SKU-001")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        ProductResponse response = productService.create(request);

        assertThat(response.sku()).isEqualTo("SKU-001");
        assertThat(response.name()).isEqualTo("Mechanical Keyboard");
        assertThat(response.price()).isEqualByComparingTo("149.99");
        verify(eventPublisher).publish(eq(KafkaTopics.PRODUCT_EVENTS), eq(response.id().toString()), any());
        verify(appMetrics).incrementProductOperation("create");
    }

    @Test
    void createShouldThrowConflictWhenSkuExists() {
        CreateProductRequest request = new CreateProductRequest(
                "SKU-001", "Keyboard", null, new BigDecimal("99.00"), 5, "electronics"
        );
        when(productRepository.existsBySkuIgnoreCaseAndDeletedAtIsNull("SKU-001")).thenReturn(true);

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("SKU-001");
    }

    @Test
    void getByIdShouldThrowWhenNotFound() {
        UUID id = UUID.randomUUID();
        when(productRepository.findByIdAndDeletedAtIsNull(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getById(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateShouldModifyProvidedFieldsOnly() {
        UUID id = UUID.randomUUID();
        Product existing = Product.builder()
                .sku("SKU-100")
                .name("Old Name")
                .price(new BigDecimal("10.00"))
                .stock(5)
                .category("books")
                .active(true)
                .build();
        existing.setId(id);

        when(productRepository.findByIdAndDeletedAtIsNull(id)).thenReturn(Optional.of(existing));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse updated = productService.update(id, new UpdateProductRequest(
                "New Name", null, new BigDecimal("15.50"), null, null, null
        ));

        assertThat(updated.name()).isEqualTo("New Name");
        assertThat(updated.price()).isEqualByComparingTo("15.50");
        assertThat(updated.stock()).isEqualTo(5);
        assertThat(updated.category()).isEqualTo("books");
    }

    @Test
    void deleteShouldSoftDeleteAndPublishEvent() {
        UUID id = UUID.randomUUID();
        Product existing = Product.builder()
                .sku("SKU-200")
                .name("Mouse")
                .price(new BigDecimal("49.00"))
                .stock(10)
                .active(true)
                .build();
        existing.setId(id);

        when(productRepository.findByIdAndDeletedAtIsNull(id)).thenReturn(Optional.of(existing));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        productService.delete(id);

        assertThat(existing.isDeleted()).isTrue();
        assertThat(existing.isActive()).isFalse();
        verify(eventPublisher).publish(eq(KafkaTopics.PRODUCT_EVENTS), eq(id.toString()), any());
    }
}
