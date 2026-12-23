package com.boilerplate.app.module.auth.service;

import com.boilerplate.app.common.exception.ConflictException;
import com.boilerplate.app.common.exception.UnauthorizedException;
import com.boilerplate.app.common.helper.StringHelper;
import com.boilerplate.app.module.auth.dto.AuthResponse;
import com.boilerplate.app.module.auth.dto.LoginRequest;
import com.boilerplate.app.module.auth.dto.RefreshTokenRequest;
import com.boilerplate.app.module.auth.dto.RegisterRequest;
import com.boilerplate.app.module.auth.dto.UserProfileResponse;
import com.boilerplate.app.module.auth.entity.Role;
import com.boilerplate.app.module.auth.entity.User;
import com.boilerplate.app.module.auth.repository.UserRepository;
import com.boilerplate.app.module.auth.security.JwtService;
import com.boilerplate.app.observability.AppMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppMetrics appMetrics;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            appMetrics.incrementAuthEvent("register", "conflict");
            throw new ConflictException("An account with this email already exists");
        }

        User user = User.builder()
                .fullName(request.fullName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.USER)
                .active(true)
                .build();

        User saved = userRepository.save(user);
        appMetrics.incrementAuthEvent("register", "success");
        log.info("Registered new user id={} email={}", saved.getId(), StringHelper.maskEmail(saved.getEmail()));

        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        User user = userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));

        appMetrics.incrementAuthEvent("login", "success");
        log.info("User logged in id={} email={}", user.getId(), StringHelper.maskEmail(user.getEmail()));
        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String token = request.refreshToken();
        if (!jwtService.isRefreshTokenValid(token)) {
            appMetrics.incrementAuthEvent("refresh", "invalid");
            throw new UnauthorizedException("Invalid or expired refresh token");
        }

        String email = jwtService.extractSubject(token);
        User user = userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull(email)
                .filter(User::isEnabled)
                .orElseThrow(() -> new UnauthorizedException("User account is unavailable"));

        appMetrics.incrementAuthEvent("refresh", "success");
        return buildAuthResponse(user);
    }

    public UserProfileResponse toProfile(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt()
        );
    }

    private AuthResponse buildAuthResponse(User user) {
        return new AuthResponse(
                "Bearer",
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user),
                jwtService.getAccessTokenExpirationSeconds(),
                toProfile(user)
        );
    }
}
