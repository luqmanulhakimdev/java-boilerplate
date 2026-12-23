package com.boilerplate.app;

import com.boilerplate.app.common.constant.HeaderConstants;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthAndCorrelationHeadersShouldWork() throws Exception {
        String customCorrelationId = "corr-test-12345";

        mockMvc.perform(get("/api/v1/health")
                        .header(HeaderConstants.CORRELATION_ID, customCorrelationId))
                .andExpect(status().isOk())
                .andExpect(header().string(HeaderConstants.CORRELATION_ID, customCorrelationId))
                .andExpect(header().exists(HeaderConstants.REQUEST_ID))
                .andExpect(header().string(HeaderConstants.API_VERSION, "v1"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.correlationId").value(customCorrelationId))
                .andExpect(jsonPath("$.data.status").value("UP"));
    }

    @Test
    void authAndProductCrudWithIdempotencyShouldWorkEndToEnd() throws Exception {
        // 1. Register user
        String registerPayload = """
                {
                  "fullName": "Test Engineer",
                  "email": "engineer@example.com",
                  "password": "Password123!"
                }
                """;

        MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode registerJson = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String accessToken = registerJson.path("data").path("accessToken").asText();
        String refreshToken = registerJson.path("data").path("refreshToken").asText();

        // 2. Duplicate registration returns 409 Conflict
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        // 3. Authenticated /me succeeds, /admin-check returns 403 for USER role
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HeaderConstants.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("engineer@example.com"));

        mockMvc.perform(get("/api/v1/auth/admin-check")
                        .header(HeaderConstants.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // 4. Refresh token succeeds
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

        // 5. Unauthenticated POST /products returns 401
        String createProductPayload = """
                {
                  "sku": "KB-2026",
                  "name": "Wireless Keyboard",
                  "description": "Low-profile mechanical keyboard",
                  "price": 129.99,
                  "stock": 40,
                  "category": "peripherals"
                }
                """;

        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProductPayload))
                .andExpect(status().isUnauthorized());

        // 6. Authenticated POST /products with Idempotency-Key creates product
        String idempotencyKey = "idem-product-kb-2026";
        MvcResult createResult = mockMvc.perform(post("/api/v1/products")
                        .header(HeaderConstants.AUTHORIZATION, "Bearer " + accessToken)
                        .header(HeaderConstants.IDEMPOTENCY_KEY, idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProductPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sku").value("KB-2026"))
                .andReturn();

        String productId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asText();
        assertThat(productId).isNotBlank();

        // 7. Replaying same Idempotency-Key returns cached response with replay header (not 409)
        mockMvc.perform(post("/api/v1/products")
                        .header(HeaderConstants.AUTHORIZATION, "Bearer " + accessToken)
                        .header(HeaderConstants.IDEMPOTENCY_KEY, idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProductPayload))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.data.id").value(productId));

        // 8. GET by ID & list search
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Wireless Keyboard"));

        mockMvc.perform(get("/api/v1/products").param("keyword", "Wireless"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        // 9. PATCH update
        mockMvc.perform(patch("/api/v1/products/" + productId)
                        .header(HeaderConstants.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 119.50, \"stock\": 35}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(119.50))
                .andExpect(jsonPath("$.data.stock").value(35));

        // 10. DELETE soft delete -> subsequent GET returns 404
        mockMvc.perform(delete("/api/v1/products/" + productId)
                        .header(HeaderConstants.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void validationErrorsShouldReturnStructuredFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"email\":\"not-an-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors").isArray())
                .andExpect(jsonPath("$.errors.length()").value(3));
    }
}
