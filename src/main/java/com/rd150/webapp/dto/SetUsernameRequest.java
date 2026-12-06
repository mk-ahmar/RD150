package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SetUsernameRequest(
    @NotBlank(message = "Username is required.")
    @Pattern(
        regexp = "^$|^[a-z0-9_]{3,24}$",
        message = "Username must be 3–24 characters using letters, numbers, or underscores."
    )
    String username
) {
    public SetUsernameRequest {
        username = InputNormalization.normalizeUsername(username);
    }
}
