package com.syspyme.security;

import java.io.IOException;
import java.util.Map;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syspyme.common.ApiException;
import com.syspyme.tenant.TenantDataSourceRegistry;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final TenantDataSourceRegistry tenants;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtService jwtService, TenantDataSourceRegistry tenants, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.tenants = tenants;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return path.equals("/health")
                || path.equals("/error")
                || path.startsWith("/actuator")
                || path.equals("/auth/login")
                || path.equals("/auth/registerEmpresa");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Token no proporcionado.");
            return;
        }

        try {
            Claims claims = jwtService.parse(header.substring(7));
            String correo = claims.get("correo", String.class);
            String empresaNombre = claims.get("empresaNombre", String.class);
            String tipo = claims.get("tipo", String.class);
            boolean created = Boolean.TRUE.equals(claims.get("created", Boolean.class));
            boolean isAdmin = Boolean.TRUE.equals(claims.get("isAdmin", Boolean.class));
            Number userIdClaim = claims.get("userId", Number.class);
            Long userId = userIdClaim == null ? null : userIdClaim.longValue();

            AuthenticatedUser user = new AuthenticatedUser(correo, empresaNombre, userId, tipo, isAdmin, created);
            request.setAttribute(AuthAttributes.USER, user);

            if (created && empresaNombre != null) {
                TenantHandle tenant = tenants.get(empresaNombre);
                request.setAttribute(AuthAttributes.TENANT, tenant);
            }

            if (requiresAdmin(request.getRequestURI()) && !isAdmin) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Solo una empresa o administrador puede realizar esta acción.");
                return;
            }

            chain.doFilter(request, response);
        } catch (ApiException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Token inválido o expirado.");
        } catch (JwtException | IllegalArgumentException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Token inválido o expirado.");
        }
    }

    private boolean requiresAdmin(String path) {
        return path.startsWith("/inventory") || path.startsWith("/dashboard");
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), Map.of("error", message));
    }
}
