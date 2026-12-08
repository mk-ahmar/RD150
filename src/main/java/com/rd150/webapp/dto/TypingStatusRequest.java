package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotNull;

public record TypingStatusRequest(
    @NotNull(message = "Typing status is required.")
    Boolean typing
) {
}
