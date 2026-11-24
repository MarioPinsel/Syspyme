package com.syspyme.inventory.dto;

import java.math.BigDecimal;
import java.util.Map;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record UpdateProductRequest(
        @NotNull(message = "El ID del inventario es obligatorio") Long id,
        @DecimalMin(value = "0.01", message = "El precio unitario debe ser mayor que 0") BigDecimal unitPrice,
        @Positive(message = "La cantidad debe ser un número entero positivo") Integer quantity,
        @Pattern(regexp = "[A-Za-z0-9]+", message = "El código debe ser alfanumérico") String code,
        String type,
        Map<String, Object> description) {
}
