package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank(message = "First name is required.")
    @Size(max = 80, message = "First name must be 80 characters or fewer.")
    String firstName,

    @NotBlank(message = "Last name is required.")
    @Size(max = 80, message = "Last name must be 80 characters or fewer.")
    String lastName,

    @NotBlank(message = "Email ID is required.")
    @Pattern(
        regexp = "^$|^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$",
        message = "Enter a valid email address."
    )
    @Size(max = 254, message = "Email ID must be 254 characters or fewer.")
    String email,

    @NotBlank(message = "Password is required.")
    @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters.")
    String password
) {
    public RegisterRequest {
        firstName = InputNormalization.normalizeName(firstName);
        lastName = InputNormalization.normalizeName(lastName);
        email = InputNormalization.normalizeEmail(email);
    }
}
