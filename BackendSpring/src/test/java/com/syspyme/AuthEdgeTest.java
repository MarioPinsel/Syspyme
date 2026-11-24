package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import com.syspyme.security.JwtService;
import com.syspyme.support.SpringApiTest;
import com.syspyme.support.TestApi;
import com.syspyme.support.TestApi.PendingCompany;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.max=1000")
@AutoConfigureTestRestTemplate
class AuthEdgeTest extends SpringApiTest {

    @Autowired
    private JwtService jwtService;

    @Test
    void invalidLoginCodeIsRejected() {
        TestApi.Company company = api.createCompanyWithAdmin("InvalidCode");
        try {
            ResponseEntity<Map> login = api.post("/auth/login", Map.of(
                    "empresa", company.name(),
                    "empresaPassword", company.password(),
                    "usuario", company.email(),
                    "password", company.password()), null, Map.class);
            assertThat(login.getStatusCode().value()).isEqualTo(200);

            ResponseEntity<Map> invalid = api.post("/auth/verify-login",
                    Map.of("codigo", "000000"),
                    (String) login.getBody().get("token"), Map.class);
            assertThat(invalid.getStatusCode().value()).isEqualTo(400);
            assertThat(invalid.getBody().get("error")).isEqualTo("Código inválido.");
        } finally {
            api.cleanup(company);
        }
    }

    @Test
    void invalidCompanyCodeIsRejected() {
        PendingCompany pending = api.registerPendingCompany("InvalidCompanyCode");
        try {
            int code = core.queryForObject(
                    "SELECT codigo_verificacion FROM temp_Empresas WHERE correo = ?",
                    Integer.class, pending.email());
            int wrong = code == 111111 ? 222222 : 111111;

            ResponseEntity<Map> response = api.post("/auth/verify",
                    Map.of("codigo", String.valueOf(wrong)), pending.token(), Map.class);
            assertThat(response.getStatusCode().value()).isEqualTo(400);
            assertThat(response.getBody().get("error")).isEqualTo("Código inválido.");
        } finally {
            api.cleanupPending(pending);
        }
    }

    @Test
    void expiredLoginCodeIsResent() {
        TestApi.Company company = api.createCompanyWithAdmin("ExpiredLogin");
        try {
            ResponseEntity<Map> login = api.post("/auth/login", Map.of(
                    "empresa", company.name(),
                    "empresaPassword", company.password(),
                    "usuario", company.email(),
                    "password", company.password()), null, Map.class);
            assertThat(login.getStatusCode().value()).isEqualTo(200);

            int oldCode = company.tenant().jdbc().queryForObject(
                    "SELECT codigo_verificacion FROM usuarios WHERE correo = ?",
                    Integer.class, company.email());
            company.tenant().jdbc().update(
                    "UPDATE usuarios SET codigo_fecha = ? WHERE correo = ?",
                    java.sql.Timestamp.valueOf(LocalDateTime.now().minusHours(1)), company.email());

            ResponseEntity<Map> resent = api.post("/auth/verify-login",
                    Map.of("codigo", String.valueOf(oldCode)),
                    (String) login.getBody().get("token"), Map.class);
            assertThat(resent.getStatusCode().value()).isEqualTo(200);
            assertThat(resent.getBody().get("message"))
                    .isEqualTo("Código expirado. Se ha enviado uno nuevo al correo.");

            int newCode = company.tenant().jdbc().queryForObject(
                    "SELECT codigo_verificacion FROM usuarios WHERE correo = ?",
                    Integer.class, company.email());
            assertThat(newCode).isNotEqualTo(oldCode);
        } finally {
            api.cleanup(company);
        }
    }

    @Test
    void expiredCompanyCodeIsResent() {
        PendingCompany pending = api.registerPendingCompany("ExpiredCode");
        try {
            int oldCode = core.queryForObject(
                    "SELECT codigo_verificacion FROM temp_Empresas WHERE correo = ?",
                    Integer.class, pending.email());
            core.update("UPDATE temp_Empresas SET created_at = ? WHERE correo = ?",
                    java.sql.Timestamp.valueOf(LocalDateTime.now().minusHours(1)), pending.email());

            ResponseEntity<Map> resent = api.post("/auth/verify",
                    Map.of("codigo", String.valueOf(oldCode)), pending.token(), Map.class);
            assertThat(resent.getStatusCode().value()).isEqualTo(200);
            assertThat(resent.getBody().get("message"))
                    .isEqualTo("Código expirado. Se ha enviado uno nuevo al correo.");

            int newCode = core.queryForObject(
                    "SELECT codigo_verificacion FROM temp_Empresas WHERE correo = ?",
                    Integer.class, pending.email());
            assertThat(newCode).isNotEqualTo(oldCode);
        } finally {
            api.cleanupPending(pending);
        }
    }

    @Test
    void employeeCannotAccessAdminRoutes() {
        TestApi.Company company = api.createCompanyWithAdmin("Roles");
        try {
            String employeeEmail = company.email().replace("@", ".emp@");
            String employeeToken = api.createEmployee(company, employeeEmail, company.handle() + "e");

            Boolean isAdmin = jwtService.parse(employeeToken).get("isAdmin", Boolean.class);
            assertThat(isAdmin).isFalse();

            ResponseEntity<String> inventory = api.get("/inventory/getProducts", employeeToken, String.class);
            assertThat(inventory.getStatusCode().value()).isEqualTo(403);

            ResponseEntity<String> dashboard = api.get("/dashboard/stats", employeeToken, String.class);
            assertThat(dashboard.getStatusCode().value()).isEqualTo(403);

            ResponseEntity<String> customers = api.get("/customers/getCustomers", employeeToken, String.class);
            assertThat(customers.getStatusCode().value()).isEqualTo(200);

            ResponseEntity<String> adminInventory = api.get("/inventory/getProducts",
                    company.adminToken(), String.class);
            assertThat(adminInventory.getStatusCode().value()).isEqualTo(200);
        } finally {
            api.cleanup(company);
        }
    }
}
