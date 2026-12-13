package com.expensetracker.core.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.support.ApiClient;
import com.expensetracker.core.support.ApiClient.Response;
import com.expensetracker.core.support.IntegrationTestBase;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.rate-limit.auth-per-minute=3")
class AuthRateLimitIntegrationTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    int port;

    @Autowired
    StringRedisTemplate redis;

    @Test
    void loginIsRateLimitedPerClient() {
        var keys = redis.keys("rl:/api/v1/auth/login:*");
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
        ApiClient api = new ApiClient(port);
        Map<String, String> body = Map.of("email", "nobody@example.com", "password", "whatever-password");

        for (int i = 0; i < 3; i++) {
            assertThat(api.post("/api/v1/auth/login", body).status().value()).isEqualTo(401);
        }
        Response limited = api.post("/api/v1/auth/login", body);

        assertThat(limited.status().value()).isEqualTo(429);
        assertThat(limited.string("code")).isEqualTo("RATE_LIMITED");
    }
}
