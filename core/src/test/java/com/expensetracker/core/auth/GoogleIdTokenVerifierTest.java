package com.expensetracker.core.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.expensetracker.core.shared.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GoogleIdTokenVerifierTest {

    private final GoogleIdTokenVerifier verifier = GoogleTestTokens.verifier();

    @Test
    void acceptsAValidToken() {
        var identity = verifier.verify(GoogleTestTokens.token("sub-1", "a@gmail.com", "n1"), "n1");
        assertThat(identity.subject()).isEqualTo("sub-1");
        assertThat(identity.email()).isEqualTo("a@gmail.com");
        assertThat(identity.emailVerified()).isTrue();
        assertThat(identity.name()).isEqualTo("Test Person");
    }

    @Test
    void rejectsAWrongNonce() {
        String token = GoogleTestTokens.token("sub-1", "a@gmail.com", "n1");
        assertInvalid(() -> verifier.verify(token, "other"));
    }

    @Test
    void rejectsAnotherAudience() {
        String token = GoogleTestTokens.token("sub-1", "a@gmail.com", "n1",
                Map.of("aud", List.of("someone-else.apps.googleusercontent.com")));
        assertInvalid(() -> verifier.verify(token, "n1"));
    }

    @Test
    void rejectsAnotherIssuer() {
        String token = GoogleTestTokens.token("sub-1", "a@gmail.com", "n1", Map.of("iss", "https://evil.example"));
        assertInvalid(() -> verifier.verify(token, "n1"));
    }

    @Test
    void rejectsAnExpiredToken() {
        Instant past = Instant.now().minusSeconds(7200);
        String token = GoogleTestTokens.token("sub-1", "a@gmail.com", "n1",
                Map.of("iat", past, "exp", past.plusSeconds(600)));
        assertInvalid(() -> verifier.verify(token, "n1"));
    }

    @Test
    void rejectsATamperedToken() {
        String token = GoogleTestTokens.token("sub-1", "a@gmail.com", "n1");
        String[] parts = token.split("\\.");
        String tampered = parts[0] + "." + parts[1] + "x." + parts[2];
        assertInvalid(() -> verifier.verify(tampered, "n1"));
    }

    @Test
    void isOffWithoutAClientId() {
        var off = new GoogleIdTokenVerifier("", "https://www.googleapis.com/oauth2/v3/certs");
        assertThatThrownBy(() -> off.verify("x", "n"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("OAUTH_DISABLED"));
    }

    private static void assertInvalid(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("INVALID_ID_TOKEN"));
    }
}
