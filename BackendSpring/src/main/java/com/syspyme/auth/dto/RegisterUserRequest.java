package com.syspyme.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterUserRequest(
        @NotBlank(message = "El nombre no puede ir vacío")
        @Size(max = 50, message = "El nombre no puede tener más de 50 caracteres")
        String nombre,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "Email inválido")
        @Size(max = 50, message = "El correo no puede tener más de 50 caracteres")
        String correo,

        @NotBlank(message = "El handle no puede ir vacío")
        @Size(min = 3, max = 20, message = "El handle debe tener entre 3 y 20 caracteres")
        String handle,

        @NotBlank(message = "La contraseña es obligatoria")
        @Pattern(
                regexp = "^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[\\W_]).{8,}$",
                message = "La contraseña debe tener mínimo 8 caracteres, incluir mayúscula, minúscula, número y símbolo")
        String password) {
}
