package com.rd150.webapp.dto;

import java.util.Map;

public record ErrorResponse(String error, Map<String, String> errors) {

    public ErrorResponse(String error) {
        this(error, Map.of());
    }
}
