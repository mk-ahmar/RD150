package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameGroupRequest(
    @NotBlank(message = "Group name is required.")
    @Size(max = 80, message = "Group name must be 80 characters or fewer.")
    String name
) {
    public RenameGroupRequest {
        name = InputNormalization.normalizeName(name);
    }
}
