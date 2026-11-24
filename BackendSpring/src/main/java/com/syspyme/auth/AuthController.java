package com.syspyme.auth;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.syspyme.auth.dto.AuthResponse;
import com.syspyme.auth.dto.LoginRequest;
import com.syspyme.auth.dto.RegisterCompanyRequest;
import com.syspyme.auth.dto.RegisterUserRequest;
import com.syspyme.auth.dto.VerifyRequest;
import com.syspyme.common.ApiException;
import com.syspyme.security.AuthAttributes;
import com.syspyme.security.AuthenticatedUser;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/registerEmpresa")
    public ResponseEntity<AuthResponse> registerCompany(@Valid @RequestBody RegisterCompanyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerCompany(request));
    }

    @PostMapping("/registerUser")
    public ResponseEntity<Object> registerUser(
            @RequestAttribute(AuthAttributes.USER) AuthenticatedUser auth,
            @RequestAttribute(value = AuthAttributes.TENANT, required = false) TenantHandle tenant,
            @Valid @RequestBody RegisterUserRequest request) {
        if (!auth.isAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Solo una empresa o administrador puede realizar esta acción.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerUser(auth, tenant, request));
    }

    @PostMapping("/verify")
    public AuthResponse verify(
            @RequestAttribute(AuthAttributes.USER) AuthenticatedUser auth,
            @RequestAttribute(value = AuthAttributes.TENANT, required = false) TenantHandle tenant,
            @Valid @RequestBody VerifyRequest request) {
        return authService.verify(auth, tenant, request.codigo());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/verify-login")
    public AuthResponse verifyLogin(
            @RequestAttribute(AuthAttributes.USER) AuthenticatedUser auth,
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody VerifyRequest request) {
        return authService.verifyLogin(auth, tenant, request.codigo());
    }
}
