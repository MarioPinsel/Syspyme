package com.syspyme.inventory.dto;

import java.math.BigDecimal;
import java.util.Map;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record CreateProductRequest(
        @NotBlank(message = "El tipo es obligatorio") String type,
        @NotNull(message = "La descripción es obligatoria") Map<String, Object> description,
        @NotNull(message = "El precio unitario es obligatorio")
        @DecimalMin(value = "0.01", message = "El precio unitario debe ser mayor que 0")
        BigDecimal unitPrice,
        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad debe ser un número entero positivo")
        Integer quantity,
        @NotBlank(message = "El código es obligatorio")
        @Pattern(regexp = "[A-Za-z0-9]+", message = "El código debe ser alfanumérico")
        String code) {
}
