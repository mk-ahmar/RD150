package com.rd150.webapp.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record AddGroupMembersRequest(
    @NotEmpty(message = "Select at least one friend to add.")
    List<Long> userIds
) {
}
