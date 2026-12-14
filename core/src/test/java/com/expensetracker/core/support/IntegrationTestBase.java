package com.expensetracker.core.support;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Boots the whole application on a random port against real PostgreSQL and Redis: Testcontainers when Docker is
 * available, otherwise servers named by TEST_DB_URL, TEST_REDIS_HOST and TEST_REDIS_PORT. Skipped when neither is.
 */
@ActiveProfiles("dev")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(InfrastructureCondition.class)
@Import(TestInfrastructure.class)
public abstract class IntegrationTestBase {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.registerProperties(registry);
    }
}
