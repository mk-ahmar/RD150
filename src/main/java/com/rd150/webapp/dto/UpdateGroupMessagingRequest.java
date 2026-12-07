package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateGroupMessagingRequest(
    @NotNull(message = "Messaging preference is required.")
    Boolean messagingAllowed
) {
}
