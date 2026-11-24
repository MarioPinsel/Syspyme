package com.syspyme.sale.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record SaleItemRequest(
        @NotBlank(message = "El código es obligatorio")
        @Pattern(regexp = "[A-Za-z0-9]+", message = "El código debe ser alfanumérico")
        String code,
        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad debe ser un entero mayor a 0")
        Integer quantity) {
}
