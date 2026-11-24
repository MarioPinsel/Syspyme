package com.syspyme.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Nombre de empresa obligatorio") String empresa,
        @NotBlank(message = "Contraseña de empresa obligatoria") String empresaPassword,
        @NotBlank(message = "Usuario o correo obligatorio") String usuario,
        @NotBlank(message = "Contraseña de usuario obligatoria") String password) {
}
