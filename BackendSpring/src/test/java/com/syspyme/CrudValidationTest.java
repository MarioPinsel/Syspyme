package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.syspyme.support.SpringApiTest;
import com.syspyme.support.TestApi;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.max=1000")
@AutoConfigureTestRestTemplate
class CrudValidationTest extends SpringApiTest {

    @Test
    void customerAndProductCrudAndValidation() {
        TestApi.Company company = api.createCompanyWithAdmin("Crud");
        try {
            ResponseEntity<Map> customer = api.post("/customers/createCustomer", Map.of(
                    "name", "Cliente Original",
                    "document", "1098765432",
                    "phone", "3001234567",
                    "email", "cliente.crud@syspyme.local"), company.adminToken(), Map.class);
            assertThat(customer.getStatusCode().value()).isEqualTo(201);
            Number customerId = (Number) ((Map<?, ?>) customer.getBody().get("data")).get("id");

            ResponseEntity<Map> duplicateCustomer = api.post("/customers/createCustomer", Map.of(
                    "name", "Cliente Duplicado",
                    "document", "1098765432",
                    "phone", "3001234567",
                    "email", "otro@syspyme.local"), company.adminToken(), Map.class);
            assertThat(duplicateCustomer.getStatusCode().value()).isEqualTo(409);

            ResponseEntity<Map> updatedCustomer = api.exchange("/customers/updateCustomer",
                    HttpMethod.PATCH, Map.of("id", customerId, "name", "Cliente Actualizado"),
                    jsonHeaders(company.adminToken()), Map.class);
            assertThat(updatedCustomer.getStatusCode().value()).isEqualTo(201);

            ResponseEntity<Map> customers = api.get("/customers/getCustomers",
                    company.adminToken(), Map.class);
            assertThat((List<?>) customers.getBody().get("data"))
                    .anyMatch(item -> "Cliente Actualizado".equals(((Map<?, ?>) item).get("nombre")));

            ResponseEntity<Map> product = api.post("/inventory/createProduct", Map.of(
                    "type", "Crud",
                    "description", Map.of("texto", "Producto CRUD"),
                    "unitPrice", 1000,
                    "quantity", 10,
                    "code", "CRUD001"), company.adminToken(), Map.class);
            assertThat(product.getStatusCode().value()).isEqualTo(201);

            ResponseEntity<Map> duplicateProduct = api.post("/inventory/createProduct", Map.of(
                    "type", "Crud",
                    "description", Map.of("texto", "Producto CRUD"),
                    "unitPrice", 1000,
                    "quantity", 10,
                    "code", "CRUD001"), company.adminToken(), Map.class);
            assertThat(duplicateProduct.getStatusCode().value()).isEqualTo(409);

            ResponseEntity<Map> invalidProduct = api.post("/inventory/createProduct", Map.of(
                    "type", "Crud",
                    "description", Map.of("texto", "Precio inválido"),
                    "unitPrice", 0,
                    "quantity", 10,
                    "code", "CRUD002"), company.adminToken(), Map.class);
            assertThat(invalidProduct.getStatusCode().value()).isEqualTo(400);

            List<Map<String, Object>> products = api.get("/inventory/getProducts",
                    company.adminToken(), List.class).getBody();
            Map<String, Object> productView = products.stream()
                    .filter(item -> "CRUD001".equals(((Map<?, ?>) item.get("product")).get("codigo")))
                    .findFirst().orElseThrow();
            Number inventoryId = (Number) productView.get("inventoryId");

            ResponseEntity<Map> updatedProduct = api.exchange("/inventory/updateProduct",
                    HttpMethod.PATCH, Map.of("id", inventoryId, "unitPrice", 2000, "quantity", 7),
                    jsonHeaders(company.adminToken()), Map.class);
            assertThat(updatedProduct.getStatusCode().value()).isEqualTo(200);

            products = api.get("/inventory/getProducts", company.adminToken(), List.class).getBody();
            Map<String, Object> updatedView = products.stream()
                    .filter(item -> "CRUD001".equals(((Map<?, ?>) item.get("product")).get("codigo")))
                    .findFirst().orElseThrow();
            assertThat(((Number) updatedView.get("cantidad")).intValue()).isEqualTo(7);
            assertThat(((Map<?, ?>) updatedView.get("product")).get("precioUnitario")).isNotNull();

            ResponseEntity<Map> deleted = api.exchange("/inventory/deleteProducts",
                    HttpMethod.DELETE, Map.of("id", "CRUD001"), jsonHeaders(company.adminToken()), Map.class);
            assertThat(deleted.getStatusCode().value()).isEqualTo(200);
            assertThat(deleted.getBody().get("deleted")).isEqualTo(true);

            ResponseEntity<List> afterDelete = api.get("/inventory/getProducts",
                    company.adminToken(), List.class);
            assertThat(afterDelete.getBody()).isEmpty();
        } finally {
            api.cleanup(company);
        }
    }

    @Test
    void invalidSaleAndUnknownRoute() {
        TestApi.Company company = api.createCompanyWithAdmin("Errors");
        try {
            ResponseEntity<Map> invalidSale = api.post("/sales/createSale", Map.of(
                    "document", "1012345678",
                    "items", List.of(),
                    "paymentMethod", "EFECTIVO",
                    "paymentType", "CONTADO"), company.adminToken(), Map.class);
            assertThat(invalidSale.getStatusCode().value()).isEqualTo(400);

            ResponseEntity<String> unknown = api.get("/ruta-inexistente", company.adminToken(), String.class);
            assertThat(unknown.getStatusCode().value()).isEqualTo(404);

            HttpHeaders headers = jsonHeaders(company.adminToken());
            ResponseEntity<String> invalidJson = rest.exchange(
                    "http://localhost:" + port + "/inventory/createProduct",
                    HttpMethod.POST, new HttpEntity<>("{invalido", headers), String.class);
            assertThat(invalidJson.getStatusCode().value()).isEqualTo(400);
        } finally {
            api.cleanup(company);
        }
    }

    private HttpHeaders jsonHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token);
        return headers;
    }
}
