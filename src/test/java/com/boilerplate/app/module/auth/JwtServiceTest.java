package com.boilerplate.app.module.auth;

import com.boilerplate.app.module.auth.entity.Role;
import com.boilerplate.app.module.auth.entity.User;
import com.boilerplate.app.module.auth.security.JwtProperties;
import com.boilerplate.app.module.auth.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;
    private User user;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties(
                "dGVzdC1zZWNyZXQta2V5LXRoYXQtaXMtYXQtbGVhc3QtMzItYnl0ZXMtbG9uZy1mb3ItaHMyNTY=",
                900_000L,
                604_800_000L,
                "java-boilerplate-test"
        );
        jwtService = new JwtService(properties);

        user = User.builder()
                .fullName("Jane Doe")
                .email("jane@example.com")
                .passwordHash("hashed")
                .role(Role.USER)
                .active(true)
                .build();
        user.setId(UUID.randomUUID());
    }

    @Test
    void shouldGenerateAndValidateAccessToken() {
        String token = jwtService.generateAccessToken(user);

        assertThat(jwtService.extractSubject(token)).isEqualTo("jane@example.com");
        assertThat(jwtService.extractUserId(token)).isEqualTo(user.getId().toString());
        assertThat(jwtService.isAccessTokenValid(token, "jane@example.com")).isTrue();
        assertThat(jwtService.isAccessTokenValid(token, "other@example.com")).isFalse();
        assertThat(jwtService.isRefreshTokenValid(token)).isFalse();
    }

    @Test
    void shouldGenerateAndValidateRefreshToken() {
        String refreshToken = jwtService.generateRefreshToken(user);

        assertThat(jwtService.isRefreshTokenValid(refreshToken)).isTrue();
        assertThat(jwtService.isAccessTokenValid(refreshToken, "jane@example.com")).isFalse();
    }

    @Test
    void shouldRejectTamperedToken() {
        String token = jwtService.generateAccessToken(user) + "tampered";

        assertThat(jwtService.isAccessTokenValid(token, "jane@example.com")).isFalse();
        assertThat(jwtService.isRefreshTokenValid(token)).isFalse();
    }
}
