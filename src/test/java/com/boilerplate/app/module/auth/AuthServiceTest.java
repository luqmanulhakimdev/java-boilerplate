package com.boilerplate.app.module.auth;

import com.boilerplate.app.common.exception.ConflictException;
import com.boilerplate.app.common.exception.UnauthorizedException;
import com.boilerplate.app.module.auth.dto.AuthResponse;
import com.boilerplate.app.module.auth.dto.LoginRequest;
import com.boilerplate.app.module.auth.dto.RefreshTokenRequest;
import com.boilerplate.app.module.auth.dto.RegisterRequest;
import com.boilerplate.app.module.auth.entity.Role;
import com.boilerplate.app.module.auth.entity.User;
import com.boilerplate.app.module.auth.repository.UserRepository;
import com.boilerplate.app.module.auth.security.JwtService;
import com.boilerplate.app.module.auth.service.AuthService;
import com.boilerplate.app.observability.AppMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private AppMetrics appMetrics;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, authenticationManager, jwtService, appMetrics);
    }

    @Test
    void registerShouldCreateUserAndReturnTokens() {
        RegisterRequest request = new RegisterRequest("Alice Smith", "Alice@Example.com", "StrongPass123");
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(jwtService.generateAccessToken(any())).thenReturn("access-jwt");
        when(jwtService.generateRefreshToken(any())).thenReturn("refresh-jwt");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);

        AuthResponse response = authService.register(request);

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.refreshToken()).isEqualTo("refresh-jwt");
        assertThat(response.user().email()).isEqualTo("alice@example.com");
        assertThat(response.user().role()).isEqualTo(Role.USER);
        verify(appMetrics).incrementAuthEvent("register", "success");
    }

    @Test
    void registerShouldThrowConflictWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("Alice", "alice@example.com", "StrongPass123");
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginShouldAuthenticateAndReturnTokens() {
        User user = User.builder()
                .fullName("Alice")
                .email("alice@example.com")
                .passwordHash("hash")
                .role(Role.USER)
                .active(true)
                .build();
        user.setId(UUID.randomUUID());

        when(userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull("alice@example.com"))
                .thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(user)).thenReturn("access-jwt");
        when(jwtService.generateRefreshToken(user)).thenReturn("refresh-jwt");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);

        AuthResponse response = authService.login(new LoginRequest("alice@example.com", "StrongPass123"));

        assertThat(response.accessToken()).isEqualTo("access-jwt");
        verify(authenticationManager).authenticate(any());
    }

    @Test
    void refreshTokenShouldRejectInvalidToken() {
        when(jwtService.isRefreshTokenValid("bad-token")).thenReturn(false);

        assertThatThrownBy(() -> authService.refreshToken(new RefreshTokenRequest("bad-token")))
                .isInstanceOf(UnauthorizedException.class);
    }
}
