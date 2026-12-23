package com.boilerplate.app.module.integration.dto;

public record ExternalPostDto(
        Long id,
        Long userId,
        String title,
        String body
) {}
