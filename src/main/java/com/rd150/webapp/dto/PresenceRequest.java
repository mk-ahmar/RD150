package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotNull;

public record PresenceRequest(
    @NotNull(message = "Active flag is required.")
    Boolean active
) {
}
