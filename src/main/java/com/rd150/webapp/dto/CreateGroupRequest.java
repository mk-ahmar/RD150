package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateGroupRequest(
    @NotBlank(message = "Group name is required.")
    @Size(max = 80, message = "Group name must be 80 characters or fewer.")
    String name,
    List<Long> memberIds
) {
    public CreateGroupRequest {
        name = InputNormalization.normalizeName(name);
    }
}
