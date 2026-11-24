package com.syspyme.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;

import com.syspyme.tenant.TenantDataSourceRegistry;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

public class TestApi {

    public record Company(
            String name,
            String email,
            String password,
            String handle,
            String dbName,
            String companyToken,
            String adminToken,
            TenantHandle tenant) {

        public Company withAdminToken(String token) {
            return new Company(name, email, password, handle, dbName, companyToken, token, tenant);
        }
    }

    private final TestRestTemplate rest;
    private final int port;
    private final JdbcTemplate core;
    private final TenantDataSourceRegistry tenants;

    public TestApi(TestRestTemplate rest, int port, JdbcTemplate core, TenantDataSourceRegistry tenants) {
        this.rest = rest;
        this.port = port;
        this.core = core;
        this.tenants = tenants;
    }

    public record PendingCompany(String name, String email, String password, String token) {
    }

    public PendingCompany registerPendingCompany(String prefix) {
        String suffix = Long.toString(System.nanoTime(), 36);
        String name = prefix + " " + suffix;
        String email = prefix.toLowerCase() + suffix + "@syspyme.local";
        String password = "Demo1234!";

        ResponseEntity<Map> register = post("/auth/registerEmpresa", Map.of(
                "nombre", name,
                "nit", "9001234567",
                "correo", email,
                "password", password), null, Map.class);
        assertThat(register.getStatusCode().value()).isEqualTo(201);
        return new PendingCompany(name, email, password, (String) register.getBody().get("token"));
    }

    public void cleanupPending(PendingCompany company) {
        if (company == null) {
            return;
        }
        core.update("DELETE FROM temp_Empresas WHERE correo = ?", company.email());
        core.update("DELETE FROM empresas WHERE LOWER(nombre) = LOWER(?)", company.name());
    }

    public Company createCompany(String prefix) {
        PendingCompany pending = registerPendingCompany(prefix);
        String suffix = Long.toString(System.nanoTime(), 36);
        String name = pending.name();
        String email = pending.email();
        String password = pending.password();
        String handle = "u" + suffix;

        int code = core.queryForObject(
                "SELECT codigo_verificacion FROM temp_Empresas WHERE correo = ?", Integer.class, email);
        ResponseEntity<Map> verified = post("/auth/verify",
                Map.of("codigo", String.valueOf(code)),
                pending.token(), Map.class);
        assertThat(verified.getStatusCode().value()).isEqualTo(200);

        String dbName = core.queryForObject(
                "SELECT db_name FROM empresas WHERE LOWER(nombre) = LOWER(?)", String.class, name);
        TenantHandle tenant = tenants.get(name);

        return new Company(name, email, password, handle, dbName, (String) verified.getBody().get("token"),
                null, tenant);
    }

    public Company createCompanyWithAdmin(String prefix) {
        Company company = createCompany(prefix);

        ResponseEntity<Map> register = post("/auth/registerUser", Map.of(
                "nombre", "Admin " + prefix,
                "correo", company.email(),
                "handle", company.handle(),
                "password", company.password()), company.companyToken(), Map.class);
        assertThat(register.getStatusCode().value()).isEqualTo(201);

        int code = company.tenant().jdbc().queryForObject(
                "SELECT codigo_verificacion FROM temp_Usuarios WHERE correo = ?",
                Integer.class, company.email());
        ResponseEntity<Map> verified = post("/auth/verify",
                Map.of("codigo", String.valueOf(code)),
                (String) register.getBody().get("token"), Map.class);
        assertThat(verified.getStatusCode().value()).isEqualTo(200);

        return company.withAdminToken((String) verified.getBody().get("token"));
    }

    public String createEmployee(Company company, String email, String handle) {
        ResponseEntity<Map> created = post("/auth/registerUser", Map.of(
                "nombre", "Empleado " + handle,
                "correo", email,
                "handle", handle,
                "password", company.password()), company.adminToken(), Map.class);
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        return login(company, email, company.password());
    }

    public String login(Company company, String email, String password) {
        ResponseEntity<Map> login = post("/auth/login", Map.of(
                "empresa", company.name().toLowerCase(),
                "empresaPassword", company.password(),
                "usuario", email,
                "password", password), null, Map.class);
        assertThat(login.getStatusCode().value()).isEqualTo(200);

        int code = company.tenant().jdbc().queryForObject(
                "SELECT codigo_verificacion FROM usuarios WHERE correo = ?", Integer.class, email);
        ResponseEntity<Map> verified = post("/auth/verify-login",
                Map.of("codigo", String.valueOf(code)),
                (String) login.getBody().get("token"), Map.class);
        assertThat(verified.getStatusCode().value()).isEqualTo(200);
        return (String) verified.getBody().get("token");
    }

    public void cleanup(Company company) {
        if (company == null) {
            return;
        }
        try {
            tenants.drop(company.dbName());
            core.update("DELETE FROM empresas WHERE LOWER(nombre) = LOWER(?)", company.name());
            core.update("DELETE FROM temp_Empresas WHERE correo = ?", company.email());
        } catch (Exception ignored) {
            // La limpieza no debe ocultar el resultado de la prueba.
        }
    }

    public <T> ResponseEntity<T> post(String path, Object body, String token, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange("http://localhost:" + port + path, HttpMethod.POST,
                new HttpEntity<>(body, headers), type);
    }

    public <T> ResponseEntity<T> get(String path, String token, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange("http://localhost:" + port + path, HttpMethod.GET,
                new HttpEntity<>(headers), type);
    }

    public <T> ResponseEntity<T> exchange(String path, HttpMethod method, Object body,
            HttpHeaders headers, Class<T> type) {
        return rest.exchange("http://localhost:" + port + path, method,
                new HttpEntity<>(body, headers), type);
    }

    public JdbcTemplate core() {
        return core;
    }

    public TenantDataSourceRegistry tenants() {
        return tenants;
    }

    public int port() {
        return port;
    }
}
