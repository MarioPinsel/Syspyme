package com.syspyme.auth;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.syspyme.auth.dto.AuthResponse;
import com.syspyme.auth.dto.LoginRequest;
import com.syspyme.auth.dto.RegisterCompanyRequest;
import com.syspyme.auth.dto.RegisterUserRequest;
import com.syspyme.common.ApiException;
import com.syspyme.company.CompanyRepository;
import com.syspyme.company.CompanyRepository.CompanyRow;
import com.syspyme.company.CompanyRepository.TempCompanyRow;
import com.syspyme.config.AppProperties;
import com.syspyme.mail.MailService;
import com.syspyme.security.AuthenticatedUser;
import com.syspyme.security.JwtService;
import com.syspyme.tenant.TenantDataSourceRegistry;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;
import com.syspyme.tenant.TenantNames;
import com.syspyme.user.UserRepository;
import com.syspyme.user.UserRepository.TempUserRow;
import com.syspyme.user.UserRepository.UserRow;

@Service
public class AuthService {

    private static final Duration SHORT_TOKEN = Duration.ofMinutes(15);
    private static final Duration SESSION_TOKEN = Duration.ofDays(1);

    private final CompanyRepository companies;
    private final TenantDataSourceRegistry tenants;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MailService mailService;
    private final AppProperties properties;

    public AuthService(CompanyRepository companies, TenantDataSourceRegistry tenants,
            PasswordEncoder passwordEncoder, JwtService jwtService, MailService mailService,
            AppProperties properties) {
        this.companies = companies;
        this.tenants = tenants;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.mailService = mailService;
        this.properties = properties;
    }

    public AuthResponse registerCompany(RegisterCompanyRequest request) {
        if (companies.findByEmail(request.correo()).isPresent()
                || companies.findByName(request.nombre()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "La empresa ya existe.");
        }
        if (companies.findTempByEmail(request.correo()).isPresent()
                || companies.findTempByName(request.nombre()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Registro pendiente de verificación.");
        }

        int code = generateCode();
        companies.createTemp(request.nombre(), request.nit(), request.correo(),
                passwordEncoder.encode(request.password()), code, LocalDateTime.now());
        mailService.sendVerificationEmail(request.correo(), code);

        String token = jwtService.create(Map.of(
                "correo", request.correo(),
                "tipo", "empresa",
                "empresaNombre", request.nombre(),
                "created", false), SHORT_TOKEN);
        return new AuthResponse("Código de verificación enviado al correo.", token);
    }

    public Object registerUser(AuthenticatedUser auth, TenantHandle tenant, RegisterUserRequest request) {
        UserRepository users = new UserRepository(tenant.jdbc());
        if (users.findByEmail(request.correo()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "El correo ya está registrado.");
        }
        if (users.findByEmailOrHandle(request.handle()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "El handle ya está registrado.");
        }

        String hashed = passwordEncoder.encode(request.password());

        if (auth.userId() != null && auth.userId() == 1L) {
            UserRow user = users.create(request.nombre(), request.correo(), request.handle(), hashed, "empleado");
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("message", "Usuario creado correctamente por el administrador.");
            response.put("user", user);
            return response;
        }

        if (users.findTempByEmail(request.correo()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Registro pendiente de verificación.");
        }

        int code = generateCode();
        users.createTemp(request.nombre(), request.correo(), request.handle(), hashed, code, LocalDateTime.now());
        mailService.sendVerificationEmail(request.correo(), code);

        String token = jwtService.create(Map.of(
                "correo", request.correo(),
                "tipo", "usuario",
                "empresaNombre", auth.empresaNombre(),
                "created", true), SHORT_TOKEN);
        return new AuthResponse("Código de verificación enviado al correo.", token);
    }

    public AuthResponse verify(AuthenticatedUser auth, TenantHandle tenant, String codigo) {
        if ("empresa".equals(auth.tipo())) {
            return verifyCompany(auth, codigo);
        }
        if ("usuario".equals(auth.tipo())) {
            return verifyUser(auth, tenant, codigo);
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "Token de verificación inválido.");
    }

    public AuthResponse login(LoginRequest request) {
        CompanyRow company = companies.findByName(request.empresa())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "La empresa no existe."));

        TenantHandle tenant = tenants.get(company.nombre());
        UserRepository users = new UserRepository(tenant.jdbc());

        if (!passwordEncoder.matches(request.empresaPassword(), company.password())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Contraseña de empresa incorrecta.");
        }

        UserRow user = users.findByEmailOrHandle(request.usuario())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "El usuario no existe."));

        if (!passwordEncoder.matches(request.password(), user.password())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Contraseña de usuario incorrecta.");
        }

        int code = generateCode();
        users.updateLoginCode(user.correo(), code, LocalDateTime.now());
        mailService.sendVerificationEmail(user.correo(), code);

        String token = jwtService.create(Map.of(
                "correo", user.correo(),
                "empresaNombre", company.nombre(),
                "created", true), SHORT_TOKEN);
        return new AuthResponse("Código de inicio de sesión enviado al correo.", token);
    }

    public AuthResponse verifyLogin(AuthenticatedUser auth, TenantHandle tenant, String codigo) {
        UserRepository users = new UserRepository(tenant.jdbc());
        UserRow user = users.findByEmail(auth.correo())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "El usuario no existe."));

        if (user.codigoFecha() != null && isExpired(user.codigoFecha())) {
            int newCode = generateCode();
            users.updateLoginCode(user.correo(), newCode, LocalDateTime.now());
            mailService.sendVerificationEmail(user.correo(), newCode);
            String token = shortToken(user.correo(), auth.empresaNombre(), true);
            return new AuthResponse("Código expirado. Se ha enviado uno nuevo al correo.", token);
        }

        if (!String.valueOf(codigo).equals(user.codigo())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Código inválido.");
        }

        boolean isAdmin = "admin".equals(user.rol());
        String token = jwtService.create(Map.of(
                "correo", user.correo(),
                "userId", user.id(),
                "isAdmin", isAdmin,
                "created", true,
                "empresaNombre", auth.empresaNombre()), SESSION_TOKEN);
        return new AuthResponse("Login exitoso", token);
    }

    private AuthResponse verifyCompany(AuthenticatedUser auth, String codigo) {
        TempCompanyRow temp = companies.findTempByEmail(auth.correo())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No hay un registro pendiente."));

        if (isExpired(temp.createdAt())) {
            int newCode = generateCode();
            companies.updateTempCode(temp.correo(), newCode, LocalDateTime.now());
            mailService.sendVerificationEmail(temp.correo(), newCode);
            String token = jwtService.create(Map.of(
                    "correo", temp.correo(),
                    "tipo", "empresa",
                    "empresaNombre", temp.nombre(),
                    "created", false), SHORT_TOKEN);
            return new AuthResponse("Código expirado. Se ha enviado uno nuevo al correo.", token);
        }

        if (!String.valueOf(codigo).equals(temp.codigo())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Código inválido.");
        }

        String dbName = TenantNames.normalizeDbName(temp.nombre());
        CompanyRow company = companies.create(temp.nombre(), temp.nit(), temp.correo(), temp.password(), dbName);
        try {
            tenants.provision(company.nombre(), dbName);
        } catch (RuntimeException exception) {
            companies.delete(company.nombre());
            throw exception;
        }
        companies.deleteTemp(temp.correo());

        String token = jwtService.create(Map.of(
                "isAdmin", true,
                "created", true,
                "correo", temp.correo(),
                "empresaNombre", company.nombre()), SESSION_TOKEN);
        return new AuthResponse("Registro exitoso", token);
    }

    private AuthResponse verifyUser(AuthenticatedUser auth, TenantHandle tenant, String codigo) {
        if (tenant == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Token de verificación inválido.");
        }
        UserRepository users = new UserRepository(tenant.jdbc());
        TempUserRow temp = users.findTempByEmail(auth.correo())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No hay un registro pendiente."));

        if (isExpired(temp.createdAt())) {
            int newCode = generateCode();
            users.updateTempCode(temp.correo(), newCode, LocalDateTime.now());
            mailService.sendVerificationEmail(temp.correo(), newCode);
            String token = jwtService.create(Map.of(
                    "correo", temp.correo(),
                    "tipo", "usuario",
                    "empresaNombre", auth.empresaNombre(),
                    "created", true), SHORT_TOKEN);
            return new AuthResponse("Código expirado. Se ha enviado uno nuevo al correo.", token);
        }

        if (!String.valueOf(codigo).equals(temp.codigo())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Código inválido.");
        }

        int total = users.count();
        String rol = total == 0 ? "admin" : "empleado";
        UserRow user = users.create(temp.nombre(), temp.correo(), temp.handle(), temp.password(), rol);
        users.deleteTemp(temp.correo());

        boolean isAdmin = "admin".equals(user.rol());
        String token = jwtService.create(Map.of(
                "correo", user.correo(),
                "userId", user.id(),
                "isAdmin", isAdmin,
                "created", true,
                "empresaNombre", auth.empresaNombre()), SESSION_TOKEN);
        return new AuthResponse("Registro exitoso", token);
    }

    private String shortToken(String correo, String empresaNombre, boolean created) {
        return jwtService.create(Map.of(
                "correo", correo,
                "empresaNombre", empresaNombre,
                "created", created), SHORT_TOKEN);
    }

    private boolean isExpired(LocalDateTime createdAt) {
        return Duration.between(createdAt, LocalDateTime.now()).toMinutes() > properties.getCode().getExpirationMinutes();
    }

    private int generateCode() {
        return ThreadLocalRandom.current().nextInt(100000, 1000000);
    }
}
