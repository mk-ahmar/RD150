package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
    @NotBlank(message = "First name is required.")
    @Size(max = 80, message = "First name must be 80 characters or fewer.")
    String firstName,

    @NotBlank(message = "Last name is required.")
    @Size(max = 80, message = "Last name must be 80 characters or fewer.")
    String lastName,

    @NotBlank(message = "Username is required.")
    @Pattern(
        regexp = "^$|^[a-z0-9_]{3,24}$",
        message = "Username must be 3–24 characters using letters, numbers, or underscores."
    )
    String username,

    @NotBlank(message = "Email ID is required.")
    @Pattern(
        regexp = "^$|^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$",
        message = "Enter a valid email address."
    )
    @Size(max = 254, message = "Email ID must be 254 characters or fewer.")
    String email
) {
    public UpdateProfileRequest {
        firstName = InputNormalization.normalizeName(firstName);
        lastName = InputNormalization.normalizeName(lastName);
        username = InputNormalization.normalizeUsername(username);
        email = InputNormalization.normalizeEmail(email);
    }
}
