package com.expensetracker.core.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Boots the whole application against real PostgreSQL and Redis: Testcontainers when Docker is available,
 * otherwise servers named by TEST_DB_URL / TEST_REDIS_HOST. Skipped when neither is available.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(InfrastructureCondition.class)
@Import(TestInfrastructure.class)
public @interface IntegrationTest {
}
