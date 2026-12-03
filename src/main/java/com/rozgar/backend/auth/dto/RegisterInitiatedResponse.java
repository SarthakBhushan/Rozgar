package com.rozgar.backend.auth.dto;

public record RegisterInitiatedResponse(
        String email,
        long expiresInMinutes
) {}
