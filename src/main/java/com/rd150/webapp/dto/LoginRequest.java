package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank(message = "Email ID is required.")
    @Pattern(
        regexp = "^$|^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$",
        message = "Enter a valid email address."
    )
    @Size(max = 254, message = "Email ID must be 254 characters or fewer.")
    String email,

    @NotBlank(message = "Password is required.")
    @Size(max = 128, message = "Password must be 128 characters or fewer.")
    String password
) {
    public LoginRequest {
        email = InputNormalization.normalizeEmail(email);
    }
}
