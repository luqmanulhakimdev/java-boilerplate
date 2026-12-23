package com.boilerplate.app.module.auth.dto;

import com.boilerplate.app.module.auth.entity.Role;

import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String fullName,
        String email,
        Role role,
        boolean active,
        Instant createdAt
) {}
