package com.expensetracker.core.imports;

import com.expensetracker.core.shared.ApiException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/** Calls the intel service over HTTP with the shared internal token. Its JSON uses snake_case. */
@Component
class HttpIntelClient implements IntelClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };

    private final RestClient client;
    private final ObjectMapper snake = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    HttpIntelClient(@Value("${app.intel.base-url}") String baseUrl, @Value("${app.intel.token}") String token) {
        // HTTP/1.1: uvicorn rejects the HTTP/2 upgrade the JDK client tries by default.
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader("X-Internal-Token", token)
                .defaultStatusHandler(status -> status.value() == 422, (request, response) -> {
                    Map<?, ?> body = snake.readValue(response.getBody(), Map.class);
                    throw new StatementRejected(String.valueOf(body.get("code")), String.valueOf(body.get("message")));
                })
                .defaultStatusHandler(status -> status.isError(), (request, response) -> {
                    throw unavailable();
                })
                .build();
    }

    @Override
    public ParsedStatement parse(byte[] pdf, String fileName, String password, List<String> categoryNames) {
        LinkedMultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(pdf) {
            @Override
            public String getFilename() {
                return fileName == null ? "statement.pdf" : fileName;
            }
        });
        if (password != null && !password.isEmpty()) {
            form.add("password", password);
        }
        form.add("categories", snake.writeValueAsString(categoryNames));
        try {
            String json = client.post().uri("/v1/statements/parse")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(String.class);
            return snake.readValue(json, ParsedStatement.class);
        } catch (ResourceAccessException e) {
            throw unavailable();
        }
    }

    @Override
    public Map<String, Object> patterns(String currency, List<PatternLine> transactions) {
        try {
            String body = snake.writeValueAsString(Map.of("currency", currency, "transactions", transactions));
            return client.post().uri("/v1/patterns")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(MAP);
        } catch (ResourceAccessException e) {
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "INTEL_UNAVAILABLE",
                "Statement reading is not available right now. Try again in a minute.");
    }
}
