package com.syspyme.customer.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(
        @NotNull(message = "El id del cliente es obligatorio.") Long id,
        @Size(max = 100, message = "El nombre no puede tener más de 100 caracteres.") String name,
        @Size(max = 10, message = "El documento no puede tener más de 10 caracteres.")
        @Pattern(regexp = "\\d+", message = "El documento debe contener solo números.") String document,
        @Size(max = 10, message = "El teléfono no puede tener más de 10 caracteres.")
        @Pattern(regexp = "\\d+", message = "El teléfono debe contener solo números.") String phone,
        @Email(message = "El correo no tiene un formato válido.")
        @Size(max = 50, message = "El correo no puede tener más de 50 caracteres.") String email) {
}
