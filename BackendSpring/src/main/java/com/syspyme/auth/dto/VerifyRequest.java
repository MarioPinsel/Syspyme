package com.syspyme.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyRequest(@NotBlank(message = "El código es obligatorio") String codigo) {
}
