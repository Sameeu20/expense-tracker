package com.expensetracker.core.support;

import java.util.List;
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
        public List<Map<String, Object>> list(String key) {
            return (List<Map<String, Object>>) body.get(key);
        }

        @SuppressWarnings("unchecked")
        public Map<String, Object> map(String key) {
            return (Map<String, Object>) body.get(key);
        }
    }

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient client;

    public ApiClient(int port) {
        // Each client looks like a different IP to the rate limiter, so tests do not throttle each other.
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        String clientIp = "203.0." + random.nextInt(1, 255) + "." + random.nextInt(1, 255);
        this.client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultHeader("X-Forwarded-For", clientIp)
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

    public Response put(String path, Object body, String accessToken) {
        var entity = client.put().uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + accessToken)
                .body(body)
                .retrieve()
                .toEntity(MAP);
        return new Response(entity.getStatusCode(), entity.getBody() == null ? Map.of() : entity.getBody());
    }

    public Response delete(String path, String accessToken) {
        var entity = client.delete().uri(path)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .toEntity(MAP);
        return new Response(entity.getStatusCode(), entity.getBody() == null ? Map.of() : entity.getBody());
    }

    /** GET for endpoints that answer with plain text, such as CSV. */
    public String getText(String path, String accessToken) {
        return client.get().uri(path)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(String.class);
    }

    /** GET for endpoints that answer with a JSON array. */
    public List<Map<String, Object>> getList(String path, String accessToken) {
        return client.get().uri(path)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(LIST);
    }

    /** Signs up a fresh user and returns their access token. */
    public String newUser() {
        Response signup = post("/api/v1/auth/signup", Map.of(
                "email", "user-" + java.util.UUID.randomUUID() + "@example.com",
                "password", "correct horse battery",
                "displayName", "Test user"));
        if (signup.status().value() != 201) {
            throw new AssertionError("Signup failed: " + signup.body());
        }
        return signup.string("accessToken");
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

    /** Multipart upload of one file as {@code file}, plus plain form fields. */
    public Response upload(String path, String fileName, byte[] content, Map<String, String> fields,
            String accessToken) {
        var form = new org.springframework.util.LinkedMultiValueMap<String, Object>();
        form.add("file", new org.springframework.core.io.ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        });
        fields.forEach(form::add);
        var entity = client.post().uri(path)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .header("Authorization", "Bearer " + accessToken)
                .body(form)
                .retrieve()
                .toEntity(MAP);
        return new Response(entity.getStatusCode(), entity.getBody() == null ? Map.of() : entity.getBody());
    }
}
