package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import com.syspyme.support.SpringApiTest;
import com.syspyme.support.TestApi;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.max=1000")
@AutoConfigureTestRestTemplate
class TenantIsolationTest extends SpringApiTest {

    @Test
    void companiesDoNotSeeEachOthersData() {
        TestApi.Company companyA = api.createCompanyWithAdmin("IsolationA");
        TestApi.Company companyB = api.createCompanyWithAdmin("IsolationB");
        try {
            ResponseEntity<Map> product = api.post("/inventory/createProduct", Map.of(
                    "type", "Aislado",
                    "description", Map.of("texto", "Solo empresa A"),
                    "unitPrice", 1000,
                    "quantity", 5,
                    "code", "ISO" + companyA.handle()), companyA.adminToken(), Map.class);
            assertThat(product.getStatusCode().value()).isEqualTo(201);

            ResponseEntity<Map> customer = api.post("/customers/createCustomer", Map.of(
                    "name", "Cliente A",
                    "document", "1012345678",
                    "phone", "3001234567",
                    "email", "cliente.a@syspyme.local"), companyA.adminToken(), Map.class);
            assertThat(customer.getStatusCode().value()).isEqualTo(201);

            ResponseEntity<List> productsB = api.get("/inventory/getProducts",
                    companyB.adminToken(), List.class);
            assertThat(productsB.getStatusCode().value()).isEqualTo(200);
            assertThat(productsB.getBody()).isEmpty();

            ResponseEntity<Map> customersB = api.get("/customers/getCustomers",
                    companyB.adminToken(), Map.class);
            assertThat(customersB.getStatusCode().value()).isEqualTo(200);
            assertThat((List<?>) customersB.getBody().get("data")).isEmpty();

            ResponseEntity<List> productsA = api.get("/inventory/getProducts",
                    companyA.adminToken(), List.class);
            assertThat(productsA.getBody()).hasSize(1);
        } finally {
            api.cleanup(companyA);
            api.cleanup(companyB);
        }
    }
}
