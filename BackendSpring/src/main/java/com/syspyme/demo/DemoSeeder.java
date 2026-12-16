package com.syspyme.demo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syspyme.tenant.TenantDataSourceRegistry;

/**
 * Carga la empresa demo, el administrador, productos, cliente y domicilios.
 * Se ejecuta con el perfil "seed": arranca la API localmente y la usa con HTTP,
 * igual que hacía el script de seed anterior.
 */
@Component
@Profile("seed")
public class DemoSeeder implements ApplicationRunner {

    private static final String COMPANY = "Demo SAS";
    private static final String EMAIL = "demo@syspyme.local";
    private static final String PASSWORD = "Demo1234!";
    private static final String ADMIN_HANDLE = "demo";
    private static final String ADMIN_NAME = "Administrador Demo";

    private record ApiResponse(int status, JsonNode json, String text) {
    }

    private final JdbcTemplate core;
    private final TenantDataSourceRegistry tenants;
    private final ObjectMapper objectMapper;
    private final ApplicationContext context;
    private final Environment environment;
    private final HttpClient http;
    private final String baseUrl;

    public DemoSeeder(JdbcTemplate core, TenantDataSourceRegistry tenants, ObjectMapper objectMapper,
            ApplicationContext context, Environment environment, @Value("${server.port:8080}") int port) {
        this.core = core;
        this.tenants = tenants;
        this.objectMapper = objectMapper;
        this.context = context;
        this.environment = environment;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.baseUrl = "http://127.0.0.1:" + port;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        boolean reset = args.containsOption("reset")
                || "true".equalsIgnoreCase(environment.getProperty("SEED_RESET", "false"));

        CompanyState state = ensureCompany();
        JdbcTemplate tenant = tenants.get(COMPANY).jdbc();

        String createdAdminToken = ensureAdmin(tenant, state.companyToken());
        String token = createdAdminToken != null ? createdAdminToken : login(tenant);

        ensureProducts(token);
        ensureCustomer(token);
        int deliveryCount = ensureDeliveries(token, tenant, reset);

        System.out.println("Demo lista.");
        System.out.println("  Empresa:  " + COMPANY);
        System.out.println("  Usuario:  " + EMAIL);
        System.out.println("  Handle:   " + ADMIN_HANDLE);
        System.out.println("  Password: " + PASSWORD);
        System.out.println("  Domicilios Smart City: " + deliveryCount);

        System.exit(org.springframework.boot.SpringApplication.exit(context, () -> 0));
    }

    private record CompanyState(String dbName, String companyToken) {
    }

    private CompanyState ensureCompany() throws Exception {
        List<String> rows = core.query("SELECT db_name FROM empresas WHERE nombre = ?",
                (rs, rowNum) -> rs.getString("db_name"), COMPANY);
        if (!rows.isEmpty()) {
            return new CompanyState(rows.get(0), null);
        }

        ApiResponse register = request("POST", "/auth/registerEmpresa",
                Map.of("nombre", COMPANY, "nit", "9001234567", "correo", EMAIL, "password", PASSWORD), null);
        expect(register, 201, "Registro empresa");

        String code = core.queryForObject(
                "SELECT codigo_verificacion FROM temp_Empresas WHERE correo = ?", String.class, EMAIL);

        String registerToken = register.json().path("token").asText();
        ApiResponse verify = request("POST", "/auth/verify", Map.of("codigo", code), registerToken);
        expect(verify, 200, "Verificación empresa");

        String dbName = core.queryForObject("SELECT db_name FROM empresas WHERE nombre = ?", String.class, COMPANY);
        return new CompanyState(dbName, verify.json().path("token").asText());
    }

    private String ensureAdmin(JdbcTemplate tenant, String companyToken) throws Exception {
        Integer existing = tenant.queryForObject(
                "SELECT COUNT(*) FROM usuarios WHERE correo = ?", Integer.class, EMAIL);
        if (existing != null && existing > 0) {
            return null;
        }
        if (companyToken == null) {
            throw new IllegalStateException(
                    "La empresa Demo existe pero no tiene administrador. Elimínala para recrearla.");
        }

        ApiResponse register = request("POST", "/auth/registerUser", Map.of(
                "nombre", ADMIN_NAME, "correo", EMAIL, "handle", ADMIN_HANDLE, "password", PASSWORD), companyToken);
        expect(register, 201, "Registro admin");

        String code = tenant.queryForObject(
                "SELECT codigo_verificacion FROM temp_Usuarios WHERE correo = ?", String.class, EMAIL);

        String registerToken = register.json().path("token").asText();
        ApiResponse verify = request("POST", "/auth/verify", Map.of("codigo", code), registerToken);
        expect(verify, 200, "Verificación admin");
        return verify.json().path("token").asText();
    }

    private String login(JdbcTemplate tenant) throws Exception {
        ApiResponse step = request("POST", "/auth/login", Map.of(
                "empresa", COMPANY, "empresaPassword", PASSWORD, "usuario", EMAIL, "password", PASSWORD), null);
        expect(step, 200, "Login");

        String code = tenant.queryForObject(
                "SELECT codigo_verificacion FROM usuarios WHERE correo = ?", String.class, EMAIL);

        ApiResponse verify = request("POST", "/auth/verify-login", Map.of("codigo", code),
                step.json().path("token").asText());
        expect(verify, 200, "Verificación login");
        return verify.json().path("token").asText();
    }

    private void ensureProducts(String token) throws Exception {
        ApiResponse products = request("GET", "/inventory/getProducts", null, token);
        expect(products, 200, "Listado de productos");

        List<Map<String, Object>> demoProducts = List.of(
                Map.of("code", "DEMO001", "type", "Alimento", "description", Map.of("texto", "Arroz 1 kg"),
                        "unitPrice", 4500, "quantity", 20),
                Map.of("code", "DEMO002", "type", "Alimento", "description", Map.of("texto", "Aceite 1 L"),
                        "unitPrice", 12000, "quantity", 15));

        for (Map<String, Object> product : demoProducts) {
            String code = (String) product.get("code");
            if (findProductByCode(products.json(), code) == null) {
                ApiResponse created = request("POST", "/inventory/createProduct", product, token);
                expect(created, 201, "Producto " + code);
            }
        }
    }

    private JsonNode findProductByCode(JsonNode products, String code) {
        if (products == null || !products.isArray()) {
            return null;
        }
        for (JsonNode item : products) {
            JsonNode product = item.path("product");
            if (code.equals(product.path("codigo").asText())) {
                return product;
            }
        }
        return null;
    }

    private void ensureCustomer(String token) throws Exception {
        ApiResponse customers = request("GET", "/customers/getCustomers", null, token);
        expect(customers, 200, "Listado de clientes");
        JsonNode data = customers.json().path("data");

        if (findCustomerByDocument(data, "1012345678") == null) {
            ApiResponse created = request("POST", "/customers/createCustomer", Map.of(
                    "name", "Cliente Demo",
                    "document", "1012345678",
                    "phone", "3001234567",
                    "email", "cliente.demo@syspyme.local"), token);
            expect(created, 201, "Cliente");
        }
    }

    private JsonNode findCustomerByDocument(JsonNode customers, String document) {
        if (customers == null || !customers.isArray()) {
            return null;
        }
        for (JsonNode customer : customers) {
            if (document.equals(customer.path("documento").asText())) {
                return customer;
            }
        }
        return null;
    }

    private int ensureDeliveries(String token, JdbcTemplate tenant, boolean reset) throws Exception {
        if (reset) {
            tenant.update("DELETE FROM entregas");
            System.out.println("Domicilios anteriores eliminados.");
        }

        ApiResponse deliveries = request("GET", "/deliveries", null, token);
        expect(deliveries, 200, "Listado de domicilios");
        JsonNode existing = deliveries.json().path("data");

        List<Map<String, Object>> demoDeliveries = List.of(
                Map.of("clienteNombre", "Cliente Demo Centro", "direccion", "Calle 26 # 68-35, Bogotá",
                        "latitud", 4.6486, "longitud", -74.0836, "productoCode", "DEMO001",
                        "cantidad", 2, "estadoFinal", "PENDIENTE"),
                Map.of("clienteNombre", "Cliente Demo Norte", "direccion", "Calle 72 # 10-34, Bogotá",
                        "latitud", 4.6533, "longitud", -74.0836, "productoCode", "DEMO002",
                        "cantidad", 1, "estadoFinal", "PENDIENTE"),
                Map.of("clienteNombre", "Cliente Demo Sur", "direccion", "Calle 26 Sur # 68-35, Bogotá",
                        "latitud", 4.6438, "longitud", -74.0668, "productoCode", "DEMO001",
                        "cantidad", 1, "estadoFinal", "ENTREGADO"));

        int deliveryCount = existing.isArray() ? existing.size() : 0;
        for (Map<String, Object> demo : demoDeliveries) {
            String name = (String) demo.get("clienteNombre");
            JsonNode current = findDeliveryByName(existing, name);
            JsonNode delivery = current;

            if (delivery == null) {
                Map<String, Object> body = Map.of(
                        "clienteNombre", name,
                        "direccion", demo.get("direccion"),
                        "latitud", demo.get("latitud"),
                        "longitud", demo.get("longitud"),
                        "productoCode", demo.get("productoCode"),
                        "cantidad", demo.get("cantidad"));
                ApiResponse created = request("POST", "/deliveries", body, token);
                expect(created, 201, "Domicilio " + name);
                delivery = created.json().path("data");
                deliveryCount++;
            }

            String finalState = (String) demo.get("estadoFinal");
            if (delivery != null && finalState != null
                    && !finalState.equals(delivery.path("estado").asText())) {
                ApiResponse updated = request("PATCH",
                        "/deliveries/" + delivery.path("id").asLong() + "/status",
                        Map.of("estado", finalState), token);
                expect(updated, 200, "Estado " + name);
            }
        }
        return deliveryCount;
    }

    private JsonNode findDeliveryByName(JsonNode deliveries, String name) {
        if (deliveries == null || !deliveries.isArray()) {
            return null;
        }
        for (JsonNode delivery : deliveries) {
            if (name.equals(delivery.path("cliente_nombre").asText())) {
                return delivery;
            }
        }
        return null;
    }

    private void expect(ApiResponse response, int status, String label) {
        if (response.status() != status) {
            throw new IllegalStateException(label + ": " + response.status() + " " + response.text());
        }
    }

    private ApiResponse request(String method, String path, Object body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.method(method, HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        JsonNode json = null;
        if (response.body() != null && !response.body().isBlank()) {
            try {
                json = objectMapper.readTree(response.body());
            } catch (Exception ignored) {
                json = null;
            }
        }
        return new ApiResponse(response.statusCode(), json, response.body());
    }
}
