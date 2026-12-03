package com.rozgar.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ResendOtpRequest(

        @Email
        @NotBlank(message = "Email is required")
        String email
) {}
