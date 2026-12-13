package com.expensetracker.core.support;

import com.expensetracker.core.notifications.Mailer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
public class TestInfrastructure {

    static boolean useExternalServers() {
        return System.getenv("TEST_DB_URL") != null;
    }

    private static PostgreSQLContainer postgres;
    private static GenericContainer<?> redis;

    /** Starts the containers once per JVM and shares them between test classes. */
    private static synchronized void startContainers() {
        if (postgres == null) {
            postgres = new PostgreSQLContainer("postgres:17-alpine");
            redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
            postgres.start();
            redis.start();
        }
    }

    /**
     * Registered through {@code @DynamicPropertySource} on {@link IntegrationTestBase}, not a bean, because beans
     * such as the rate-limit filter's Redis connection are created before a registrar bean would run.
     */
    static void registerProperties(DynamicPropertyRegistry registry) {
        // Tests close streak days themselves, at the times they choose.
        registry.add("app.gamification.scheduler-enabled", () -> "false");
        if (useExternalServers()) {
            registry.add("spring.datasource.url", () -> System.getenv("TEST_DB_URL"));
            registry.add("spring.datasource.username", () -> env("TEST_DB_USER", "expense"));
            registry.add("spring.datasource.password", () -> env("TEST_DB_PASSWORD", "expense"));
            registry.add("spring.data.redis.host", () -> env("TEST_REDIS_HOST", "localhost"));
            registry.add("spring.data.redis.port", () -> env("TEST_REDIS_PORT", "6379"));
        } else {
            startContainers();
            registry.add("spring.datasource.url", postgres::getJdbcUrl);
            registry.add("spring.datasource.username", postgres::getUsername);
            registry.add("spring.datasource.password", postgres::getPassword);
            registry.add("spring.data.redis.host", redis::getHost);
            registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        }
    }

    @Bean
    @Primary
    RecordingMailer recordingMailer() {
        return new RecordingMailer();
    }

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock();
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null ? fallback : value;
    }

    /** Keeps sent emails in memory so tests can read the links in them. */
    public static class RecordingMailer implements Mailer {

        public record Sent(String to, String subject, String body) {
        }

        private final List<Sent> sent = new CopyOnWriteArrayList<>();

        @Override
        public void send(String to, String subject, String body) {
            sent.add(new Sent(to, subject, body));
        }

        public List<Sent> sent() {
            return sent;
        }

        public Sent lastTo(String to) {
            return sent.reversed().stream()
                    .filter(m -> m.to().equals(to))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("No email sent to " + to));
        }

        public String lastTokenTo(String to) {
            String body = lastTo(to).body();
            int start = body.indexOf("token=") + "token=".length();
            int end = start;
            while (end < body.length() && !Character.isWhitespace(body.charAt(end))) {
                end++;
            }
            return body.substring(start, end);
        }
    }
}
