package com.site.corebanking.auth.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

public record AdminLoginRequest(
        @Schema(example = "admin")
        @NotBlank(message = "Username is required")
        @Size(max = 50)
        String username,

        @NotBlank(message = "Password is required")
        @Size(max = 72)
        String password) {
}
