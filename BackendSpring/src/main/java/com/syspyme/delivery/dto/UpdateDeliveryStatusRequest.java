package com.syspyme.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateDeliveryStatusRequest(
        @NotBlank(message = "El estado es obligatorio.")
        @Pattern(regexp = "PENDIENTE|EN_CAMINO|ENTREGADO", message = "Estado de domicilio inválido.")
        String estado) {
}
