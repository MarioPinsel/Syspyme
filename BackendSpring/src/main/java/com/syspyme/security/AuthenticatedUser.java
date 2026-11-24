package com.syspyme.security;

public record AuthenticatedUser(
        String correo,
        String empresaNombre,
        Long userId,
        String tipo,
        boolean isAdmin,
        boolean created) {
}
