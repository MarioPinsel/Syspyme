package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import com.syspyme.support.SpringApiTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.max=2")
@AutoConfigureTestRestTemplate
class RateLimitTest extends SpringApiTest {

    @Test
    void thirdLoginAttemptIsLimited() {
        Map<String, String> body = Map.of(
                "empresa", "NoExiste",
                "empresaPassword", "Demo1234!",
                "usuario", "nadie@syspyme.local",
                "password", "Demo1234!");

        ResponseEntity<Map> first = api.post("/auth/login", body, null, Map.class);
        ResponseEntity<Map> second = api.post("/auth/login", body, null, Map.class);
        ResponseEntity<Map> third = api.post("/auth/login", body, null, Map.class);

        assertThat(first.getStatusCode().value()).isEqualTo(400);
        assertThat(second.getStatusCode().value()).isEqualTo(400);
        assertThat(third.getStatusCode().value()).isEqualTo(429);
    }
}
