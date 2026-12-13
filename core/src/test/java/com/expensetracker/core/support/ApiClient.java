package com.expensetracker.core.support;

import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Thin HTTP client for integration tests; never throws on 4xx/5xx so tests can assert on them. */
public class ApiClient {

    public record Response(HttpStatusCode status, Map<String, Object> body) {

        public String string(String key) {
            return (String) body.get(key);
        }

        @SuppressWarnings("unchecked")
        public Map<String, Object> map(String key) {
            return (Map<String, Object>) body.get(key);
        }
    }

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };

    private final RestClient client;

    public ApiClient(int port) {
        this.client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                })
                .build();
    }

    public Response post(String path, Object body) {
        return post(path, body, null);
    }

    public Response post(String path, Object body, String accessToken) {
        var spec = client.post().uri(path).contentType(MediaType.APPLICATION_JSON);
        if (accessToken != null) {
            spec = spec.header("Authorization", "Bearer " + accessToken);
        }
        if (body != null) {
            spec = spec.body(body);
        }
        var entity = spec.retrieve().toEntity(MAP);
        return new Response(entity.getStatusCode(), entity.getBody() == null ? Map.of() : entity.getBody());
    }

    public Response get(String path, String accessToken) {
        var spec = client.get().uri(path);
        if (accessToken != null) {
            spec = spec.header("Authorization", "Bearer " + accessToken);
        }
        var entity = spec.retrieve().toEntity(MAP);
        return new Response(entity.getStatusCode(), entity.getBody() == null ? Map.of() : entity.getBody());
    }

    public Response patch(String path, Object body, String accessToken) {
        var entity = client.patch().uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + accessToken)
                .body(body)
                .retrieve()
                .toEntity(MAP);
        return new Response(entity.getStatusCode(), entity.getBody() == null ? Map.of() : entity.getBody());
    }
}
