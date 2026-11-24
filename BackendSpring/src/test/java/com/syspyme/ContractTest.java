package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.syspyme.tenant.TenantDataSourceRegistry;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ContractTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private JdbcTemplate core;

    @Autowired
    private TenantDataSourceRegistry tenants;

    @Test
    void flujoCompleto() {
        String suffix = String.valueOf(System.currentTimeMillis()).substring(7);
        String company = "Spring Contract " + suffix;
        String email = "spring" + suffix + "@syspyme.local";
        String password = "Demo1234!";
        TenantHandle tenant = null;

        try {
            ResponseEntity<Map> registerCompany = post("/auth/registerEmpresa", Map.of(
                    "nombre", company,
                    "nit", "9001234567",
                    "correo", email,
                    "password", password), null, Map.class);
            assertThat(registerCompany.getStatusCode().value()).isEqualTo(201);
            String companyToken = (String) registerCompany.getBody().get("token");

            int companyCode = core.queryForObject(
                    "SELECT codigo_verificacion FROM temp_Empresas WHERE correo = ?", Integer.class, email);
            ResponseEntity<Map> verifiedCompany = post("/auth/verify",
                    Map.of("codigo", String.valueOf(companyCode)), companyToken, Map.class);
            assertThat(verifiedCompany.getStatusCode().value()).isEqualTo(200);

            String dbName = core.queryForObject(
                    "SELECT db_name FROM empresas WHERE nombre = ?", String.class, company);
            tenant = tenants.get(company);

            ResponseEntity<Map> registerUser = post("/auth/registerUser", Map.of(
                    "nombre", "Admin Spring",
                    "correo", email,
                    "handle", "spr" + suffix,
                    "password", password), (String) verifiedCompany.getBody().get("token"), Map.class);
            assertThat(registerUser.getStatusCode().value()).isEqualTo(201);

            int userCode = tenant.jdbc().queryForObject(
                    "SELECT codigo_verificacion FROM temp_Usuarios WHERE correo = ?", Integer.class, email);
            ResponseEntity<Map> verifiedUser = post("/auth/verify",
                    Map.of("codigo", String.valueOf(userCode)),
                    (String) registerUser.getBody().get("token"), Map.class);
            assertThat(verifiedUser.getStatusCode().value()).isEqualTo(200);

            ResponseEntity<Map> login = post("/auth/login", Map.of(
                    "empresa", company,
                    "empresaPassword", password,
                    "usuario", email,
                    "password", password), null, Map.class);
            assertThat(login.getStatusCode().value()).isEqualTo(200);

            int loginCode = tenant.jdbc().queryForObject(
                    "SELECT codigo_verificacion FROM usuarios WHERE correo = ?", Integer.class, email);
            ResponseEntity<Map> session = post("/auth/verify-login",
                    Map.of("codigo", String.valueOf(loginCode)),
                    (String) login.getBody().get("token"), Map.class);
            assertThat(session.getStatusCode().value()).isEqualTo(200);
            String token = (String) session.getBody().get("token");

            String document = "10" + suffix;
            ResponseEntity<Map> customer = post("/customers/createCustomer", Map.of(
                    "name", "Cliente <b>Spring</b>",
                    "document", document,
                    "phone", "3001234567",
                    "email", "cliente" + suffix + "@syspyme.local"), token, Map.class);
            assertThat(customer.getStatusCode().value()).isEqualTo(201);

            String productCode = "SPR" + suffix;
            ResponseEntity<Map> product = post("/inventory/createProduct", Map.of(
                    "type", "Spring",
                    "description", Map.of("texto", "Producto Spring"),
                    "unitPrice", 1000,
                    "quantity", 10,
                    "code", productCode), token, Map.class);
            assertThat(product.getStatusCode().value()).isEqualTo(201);

            ResponseEntity<Map> sale = post("/sales/createSale", Map.of(
                    "document", document,
                    "items", List.of(Map.of("code", productCode, "quantity", 2)),
                    "paymentMethod", "EFECTIVO",
                    "paymentType", "CONTADO",
                    "creditTerm", 0), token, Map.class);
            assertThat(sale.getStatusCode().value()).isEqualTo(201);
            assertThat(sale.getBody().get("success")).isEqualTo(true);

            Number receiptId = (Number) sale.getBody().get("receiptId");
            Map<String, Object> invoice = tenant.jdbc().queryForMap(
                    "SELECT * FROM facturas WHERE id = ?", receiptId.longValue());
            assertThat(((Number) invoice.get("sub_total")).intValue()).isEqualTo(2000);
            assertThat(((Number) invoice.get("impuestos")).intValue()).isEqualTo(380);
            assertThat(((Number) invoice.get("precio_total")).intValue()).isEqualTo(2380);
            assertThat(invoice.get("forma_pago")).isEqualTo("CONTADO");
            assertThat(invoice.get("medio_pago")).isEqualTo("EFECTIVO");

            Integer stock = tenant.jdbc().queryForObject("""
                    SELECT COALESCE(SUM(cantidad), 0) FROM inventario
                    WHERE id_producto = (SELECT id FROM productos WHERE codigo = ?)
                    """, Integer.class, productCode);
            assertThat(stock).isEqualTo(8);

            ResponseEntity<String> html = get("/sales/getSale/" + receiptId.longValue(), token, String.class);
            assertThat(html.getStatusCode().value()).isEqualTo(200);
            assertThat(html.getBody()).contains("Factura");
            assertThat(html.getBody()).contains("&lt;b&gt;Spring&lt;/b&gt;");
            assertThat(html.getBody()).doesNotContain("<b>Spring</b>");

            String rollbackCode = "ROL" + suffix;
            post("/inventory/createProduct", Map.of(
                    "type", "Rollback",
                    "description", Map.of("texto", "Sin stock"),
                    "unitPrice", 500,
                    "quantity", 1,
                    "code", rollbackCode), token, Map.class);

            ResponseEntity<Map> failedSale = post("/sales/createSale", Map.of(
                    "document", document,
                    "items", List.of(
                            Map.of("code", productCode, "quantity", 2),
                            Map.of("code", rollbackCode, "quantity", 5)),
                    "paymentMethod", "EFECTIVO",
                    "paymentType", "CONTADO",
                    "creditTerm", 0), token, Map.class);
            assertThat(failedSale.getStatusCode().value()).isEqualTo(409);

            Integer stockAfter = tenant.jdbc().queryForObject("""
                    SELECT COALESCE(SUM(cantidad), 0) FROM inventario
                    WHERE id_producto = (SELECT id FROM productos WHERE codigo = ?)
                    """, Integer.class, productCode);
            assertThat(stockAfter).isEqualTo(8);

            core.update("DELETE FROM empresas WHERE nombre = ?", company);
            tenants.drop(dbName);
        } finally {
            try {
                core.update("DELETE FROM empresas WHERE nombre = ?", company);
                core.update("DELETE FROM temp_Empresas WHERE correo = ?", email);
                if (tenant != null) {
                    tenants.drop(tenant.dbName());
                }
            } catch (Exception ignored) {
                // La limpieza no debe ocultar el resultado de la prueba.
            }
        }
    }

    private <T> ResponseEntity<T> post(String path, Object body, String token, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange("http://localhost:" + port + path, HttpMethod.POST,
                new HttpEntity<>(body, headers), type);
    }

    private <T> ResponseEntity<T> get(String path, String token, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange("http://localhost:" + port + path, HttpMethod.GET,
                new HttpEntity<>(headers), type);
    }
}
