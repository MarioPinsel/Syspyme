package com.syspyme.sale.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

public record CreateSaleRequest(
        @NotBlank(message = "El documento es obligatorio.") String document,
        @NotEmpty(message = "La venta debe incluir al menos un ítem.") List<@Valid SaleItemRequest> items,
        @NotBlank(message = "El método de pago es obligatorio.")
        @Pattern(regexp = "EFECTIVO|TARJETA|TRANSFERENCIA", message = "Método de pago inválido.")
        String paymentMethod,
        @NotBlank(message = "La forma de pago es obligatoria.")
        @Pattern(regexp = "CONTADO|CREDITO", message = "La forma de pago solo puede ser CONTADO o CREDITO.")
        String paymentType,
        Integer creditTerm) {
}
