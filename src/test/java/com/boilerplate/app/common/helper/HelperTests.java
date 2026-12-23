package com.boilerplate.app.common.helper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HelperTests {

    @Test
    void cryptoHelperShouldHashAndGenerateTokens() {
        String hash1 = CryptoHelper.sha256Hex("hello-world");
        String hash2 = CryptoHelper.sha256Hex("hello-world");

        assertThat(hash1).hasSize(64).isEqualTo(hash2);
        assertThat(CryptoHelper.constantTimeEquals(hash1, hash2)).isTrue();
        assertThat(CryptoHelper.constantTimeEquals(hash1, "different")).isFalse();

        String token = CryptoHelper.generateRandomToken(32);
        assertThat(token).isNotBlank().hasSizeGreaterThanOrEqualTo(40);
    }

    @Test
    void stringHelperShouldSlugifyMaskAndTrim() {
        assertThat(StringHelper.slugify("Hello, Spring Boot 3.4!")).isEqualTo("hello-spring-boot-3-4");
        assertThat(StringHelper.slugify("   ")).isEmpty();
        assertThat(StringHelper.maskEmail("alice@example.com")).isEqualTo("al***@example.com");
        assertThat(StringHelper.maskEmail("a@b.com")).isEqualTo("*@b.com");
        assertThat(StringHelper.trimToNull("  hello  ")).isEqualTo("hello");
        assertThat(StringHelper.trimToNull("   ")).isNull();
    }

    @Test
    void dateTimeHelperShouldFormatAndCheckExpiry() {
        Instant now = DateTimeHelper.nowUtc();
        assertThat(DateTimeHelper.formatIsoUtc(now)).endsWith("Z");
        assertThat(DateTimeHelper.isExpired(now.minusSeconds(10))).isTrue();
        assertThat(DateTimeHelper.isExpired(now.plusSeconds(60))).isFalse();
        assertThat(DateTimeHelper.isExpired(null)).isTrue();
    }

    @Test
    void jsonHelperShouldSerializeAndDeserialize() {
        JsonHelper jsonHelper = new JsonHelper(new ObjectMapper());
        String json = jsonHelper.toJson(Map.of("key", "value"));

        assertThat(json).contains("\"key\":\"value\"");
        assertThat(jsonHelper.tryFromJson(json, Map.class)).isPresent();
        assertThat(jsonHelper.tryFromJson("{invalid-json", Map.class)).isEmpty();
    }
}
