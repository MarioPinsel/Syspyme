package com.syspyme.inventory.dto;

import jakarta.validation.constraints.NotBlank;

public record DeleteProductRequest(@NotBlank(message = "El campo id es obligatorio") String id) {
}
