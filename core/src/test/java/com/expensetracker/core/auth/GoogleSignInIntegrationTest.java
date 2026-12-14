package com.expensetracker.core.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.expensetracker.core.support.ApiClient;
import com.expensetracker.core.support.ApiClient.Response;
import com.expensetracker.core.support.IntegrationTestBase;
import com.expensetracker.core.support.TestInfrastructure.RecordingMailer;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Import;

@Import(GoogleTestTokens.class)
class GoogleSignInIntegrationTest extends IntegrationTestBase {

    private static final String PASSWORD = "correct horse battery";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
    }

    private Response google(String subject, String email) {
        return google(GoogleTestTokens.token(subject, email, "nonce-1"));
    }

    private Response google(String idToken) {
        return api.post("/api/v1/auth/oauth/google", Map.of("idToken", idToken, "nonce", "nonce-1"));
    }

    private static String uniqueEmail() {
        return "g-" + UUID.randomUUID() + "@gmail.com";
    }

    @Test
    void firstSignInCreatesAVerifiedAccountWithoutAPassword() {
        String email = uniqueEmail();
        Response first = google("sub-" + UUID.randomUUID(), email);

        assertThat(first.status().value()).isEqualTo(200);
        assertThat(first.map("user")).containsEntry("email", email)
                .containsEntry("emailVerified", true)
                .containsEntry("hasPassword", false)
                .containsEntry("displayName", "Test Person");
        assertThat(api.get("/api/v1/me", first.string("accessToken")).status().value()).isEqualTo(200);
    }

    @Test
    void theSameGoogleAccountSignsIntoTheSameUser() {
        String subject = "sub-" + UUID.randomUUID();
        String email = uniqueEmail();
        String firstId = (String) google(subject, email).map("user").get("id");
        // Even after the Google account's email changes, the stable subject finds the same user.
        String secondId = (String) google(subject, uniqueEmail()).map("user").get("id");
        assertThat(secondId).isEqualTo(firstId);
    }

    @Test
    void linksToAnExistingVerifiedAccountAndKeepsItsPassword() {
        String email = uniqueEmail();
        Response signup = api.post("/api/v1/auth/signup",
                Map.of("email", email, "password", PASSWORD, "displayName", "Asha"));
        api.post("/api/v1/auth/verify-email", Map.of("token", mailer.lastTokenTo(email)));

        Response linked = google("sub-" + UUID.randomUUID(), email.toUpperCase());

        assertThat(linked.map("user")).containsEntry("id", signup.map("user").get("id"))
                .containsEntry("hasPassword", true);
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD)).status().value())
                .isEqualTo(200);
    }

    @Test
    void linkingAnUnverifiedAccountRemovesThePasswordSomeoneElseMayHaveSet() {
        String email = uniqueEmail();
        Response squatter = api.post("/api/v1/auth/signup",
                Map.of("email", email, "password", PASSWORD, "displayName", "Not the owner"));

        Response owner = google("sub-" + UUID.randomUUID(), email);

        assertThat(owner.map("user")).containsEntry("id", squatter.map("user").get("id"))
                .containsEntry("emailVerified", true)
                .containsEntry("hasPassword", false);
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD)).status().value())
                .isEqualTo(401);
        assertThat(api.post("/api/v1/auth/refresh", Map.of("refreshToken", squatter.string("refreshToken")))
                .status().value()).isEqualTo(401);
    }

    @Test
    void anUnverifiedGoogleEmailIsRefused() {
        String token = GoogleTestTokens.token("sub-" + UUID.randomUUID(), uniqueEmail(), "nonce-1",
                Map.of("email_verified", false));
        Response response = google(token);
        assertThat(response.status().value()).isEqualTo(400);
        assertThat(response.string("code")).isEqualTo("PROVIDER_EMAIL_UNVERIFIED");
    }

    @Test
    void aForgedTokenIsRefused() {
        Response response = google("not-a-jwt");
        assertThat(response.status().value()).isEqualTo(401);
        assertThat(response.string("code")).isEqualTo("INVALID_ID_TOKEN");
    }

    @Test
    void aGoogleOnlyAccountCanSetAPasswordAndDeleteItselfWithoutOne() {
        String email = uniqueEmail();
        String access = google("sub-" + UUID.randomUUID(), email).string("accessToken");

        assertThat(api.post("/api/v1/me/password", Map.of("newPassword", PASSWORD), access).status().value())
                .isEqualTo(204);
        Response login = api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD));
        assertThat(login.map("user")).containsEntry("hasPassword", true);

        String other = google("sub-" + UUID.randomUUID(), uniqueEmail()).string("accessToken");
        assertThat(api.post("/api/v1/me/delete", Map.of(), other).status().value()).isEqualTo(204);
    }
}
