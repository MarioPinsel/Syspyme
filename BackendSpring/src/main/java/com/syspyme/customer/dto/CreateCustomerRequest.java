package com.syspyme.customer.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre no puede tener más de 100 caracteres.")
        String name,

        @NotBlank(message = "El documento es obligatorio.")
        @Size(max = 10, message = "El documento no puede tener más de 10 caracteres.")
        @Pattern(regexp = "\\d+", message = "El documento debe contener solo números.")
        String document,

        @NotBlank(message = "El teléfono es obligatorio.")
        @Size(max = 10, message = "El teléfono no puede tener más de 10 caracteres.")
        @Pattern(regexp = "\\d+", message = "El teléfono debe contener solo números.")
        String phone,

        @NotBlank(message = "El correo es obligatorio.")
        @Email(message = "El correo no tiene un formato válido.")
        @Size(max = 50, message = "El correo no puede tener más de 50 caracteres.")
        String email) {
}
