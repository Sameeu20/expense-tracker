package com.expensetracker.core.platform;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class SecretsCheckTest {

    private static MockEnvironment environment(String jwtSecret, String intelToken) {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("app.auth.jwt-secret", jwtSecret);
        environment.setProperty("app.intel.token", intelToken);
        return environment;
    }

    @Test
    void refusesThePlaceholderJwtSecret() {
        var check = new SecretsCheck(environment("local-docker-secret-change-me-0123456789", "a-real-random-token"));
        assertThatThrownBy(check::afterPropertiesSet).hasMessageContaining("app.auth.jwt-secret");
    }

    @Test
    void refusesAMissingIntelToken() {
        var check = new SecretsCheck(environment("9f2c7e1a4b8d3f6052c1e7a9b4d8f3c2", ""));
        assertThatThrownBy(check::afterPropertiesSet).hasMessageContaining("app.intel.token");
    }

    @Test
    void acceptsRealSecrets() {
        var check = new SecretsCheck(environment("9f2c7e1a4b8d3f6052c1e7a9b4d8f3c2", "a-real-random-token"));
        assertThatCode(check::afterPropertiesSet).doesNotThrowAnyException();
    }

    @Test
    void theDevProfileAllowsPlaceholders() {
        MockEnvironment environment = environment("local-dev-only-secret-change-me-0123456789", "");
        environment.setActiveProfiles("dev");
        assertThatCode(new SecretsCheck(environment)::afterPropertiesSet).doesNotThrowAnyException();
    }
}
