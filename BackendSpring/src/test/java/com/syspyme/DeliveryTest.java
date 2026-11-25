package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import com.syspyme.support.SpringApiTest;
import com.syspyme.support.TestApi;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.max=1000")
@AutoConfigureTestRestTemplate
class DeliveryTest extends SpringApiTest {

    @Test
    void createsListsAndUpdatesSimulatedDelivery() {
        TestApi.Company company = api.createCompanyWithAdmin("Delivery");
        try {
            String productCode = "DEL" + company.handle();
            ResponseEntity<Map> product = api.post("/inventory/createProduct", Map.of(
                    "type", "Domicilio",
                    "description", Map.of("texto", "Producto para domicilio"),
                    "unitPrice", 5000,
                    "quantity", 10,
                    "code", productCode), company.adminToken(), Map.class);
            assertThat(product.getStatusCode().value()).isEqualTo(201);

            ResponseEntity<Map> created = api.post("/deliveries", Map.of(
                    "clienteNombre", "Cliente Smart City",
                    "direccion", "Calle 26 # 68-35, Bogotá",
                    "latitud", 4.6486,
                    "longitud", -74.0836,
                    "productoCode", productCode,
                    "cantidad", 2), company.adminToken(), Map.class);
            assertThat(created.getStatusCode().value()).isEqualTo(201);
            Map<?, ?> delivery = (Map<?, ?>) created.getBody().get("data");
            Number id = (Number) delivery.get("id");
            assertThat(delivery.get("estado")).isEqualTo("PENDIENTE");

            ResponseEntity<Map> list = api.get("/deliveries", company.adminToken(), Map.class);
            assertThat(list.getStatusCode().value()).isEqualTo(200);
            assertThat((List<?>) list.getBody().get("data")).hasSize(1);

            ResponseEntity<Map> updated = api.exchange("/deliveries/" + id.longValue() + "/status",
                    HttpMethod.PATCH, Map.of("estado", "EN_CAMINO"),
                    jsonHeaders(company.adminToken()), Map.class);
            assertThat(updated.getStatusCode().value()).isEqualTo(200);
            assertThat(((Map<?, ?>) updated.getBody().get("data")).get("estado")).isEqualTo("EN_CAMINO");

            ResponseEntity<Map> invalid = api.post("/deliveries", Map.of(
                    "clienteNombre", "Sin stock",
                    "direccion", "Bogotá",
                    "latitud", 4.6486,
                    "longitud", -74.0836,
                    "productoCode", productCode,
                    "cantidad", 99), company.adminToken(), Map.class);
            assertThat(invalid.getStatusCode().value()).isEqualTo(409);
        } finally {
            api.cleanup(company);
        }
    }

    private org.springframework.http.HttpHeaders jsonHeaders(String token) {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token);
        return headers;
    }
}
