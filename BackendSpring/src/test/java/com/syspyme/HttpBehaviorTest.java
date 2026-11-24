package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import com.syspyme.support.SpringApiTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.max=1000")
@AutoConfigureTestRestTemplate
class HttpBehaviorTest extends SpringApiTest {

    @Test
    void corsPreflightAllowsFrontendOrigin() {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin("http://localhost:5173");
        headers.setAccessControlRequestMethod(HttpMethod.GET);

        ResponseEntity<String> response = rest.exchange(
                "http://localhost:" + port + "/health",
                HttpMethod.OPTIONS,
                new HttpEntity<>(headers),
                String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getAccessControlAllowOrigin())
                .isEqualTo("http://localhost:5173");
    }

    @Test
    void missingAndInvalidTokensAreRejected() {
        ResponseEntity<String> missing = api.get("/inventory/getProducts", null, String.class);
        assertThat(missing.getStatusCode().value()).isEqualTo(401);

        ResponseEntity<String> invalid = api.get("/inventory/getProducts", "token-invalido", String.class);
        assertThat(invalid.getStatusCode().value()).isEqualTo(401);
    }
}
