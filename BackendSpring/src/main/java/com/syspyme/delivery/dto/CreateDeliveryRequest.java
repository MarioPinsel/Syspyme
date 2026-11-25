package com.syspyme.delivery.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateDeliveryRequest(
        @NotBlank(message = "El nombre del cliente es obligatorio.")
        @Size(max = 100, message = "El nombre no puede tener más de 100 caracteres.")
        String clienteNombre,

        @NotBlank(message = "La dirección es obligatoria.")
        @Size(max = 150, message = "La dirección no puede tener más de 150 caracteres.")
        String direccion,

        @NotNull(message = "La latitud es obligatoria.")
        @DecimalMin(value = "-90", message = "La latitud debe estar entre -90 y 90.")
        @DecimalMax(value = "90", message = "La latitud debe estar entre -90 y 90.")
        BigDecimal latitud,

        @NotNull(message = "La longitud es obligatoria.")
        @DecimalMin(value = "-180", message = "La longitud debe estar entre -180 y 180.")
        @DecimalMax(value = "180", message = "La longitud debe estar entre -180 y 180.")
        BigDecimal longitud,

        @NotBlank(message = "El código del producto es obligatorio.")
        @Pattern(regexp = "[A-Za-z0-9]+", message = "El código debe ser alfanumérico.")
        String productoCode,

        @NotNull(message = "La cantidad es obligatoria.")
        @Positive(message = "La cantidad debe ser un entero mayor a 0.")
        Integer cantidad) {
}
