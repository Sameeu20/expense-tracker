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

class AuthFlowIntegrationTest extends IntegrationTestBase {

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

    @Test
    void signupReturnsTokensWithIndianDefaultsAndSendsVerificationEmail() {
        String email = uniqueEmail();
        Response signup = signup(email);

        assertThat(signup.status().value()).isEqualTo(201);
        assertThat(signup.string("accessToken")).isNotBlank();
        assertThat(signup.string("refreshToken")).isNotBlank();
        Map<String, Object> user = signup.map("user");
        assertThat(user).containsEntry("email", email)
                .containsEntry("emailVerified", false)
                .containsEntry("baseCurrency", "INR")
                .containsEntry("timeZone", "Asia/Kolkata")
                .containsEntry("monthStartDay", 1);
        assertThat(mailer.lastTo(email).subject()).contains("Verify your email");
    }

    @Test
    void duplicateEmailIsRejectedCaseInsensitively() {
        String email = uniqueEmail();
        signup(email);

        Response again = signup(email.toUpperCase());

        assertThat(again.status().value()).isEqualTo(409);
        assertThat(again.string("code")).isEqualTo("EMAIL_TAKEN");
    }

    @Test
    void invalidSignupReportsFieldErrors() {
        Response response = api.post("/api/v1/auth/signup",
                Map.of("email", "not-an-email", "password", "short", "displayName", "A"));

        assertThat(response.status().value()).isEqualTo(400);
        assertThat(response.string("code")).isEqualTo("VALIDATION_FAILED");
        assertThat(response.map("fields")).containsKeys("email", "password");
    }

    @Test
    void loginGivesAccessToProfileAndWrongPasswordIsRejected() {
        String email = uniqueEmail();
        signup(email);

        Response wrong = api.post("/api/v1/auth/login", Map.of("email", email, "password", "wrong password!"));
        assertThat(wrong.status().value()).isEqualTo(401);
        assertThat(wrong.string("code")).isEqualTo("INVALID_CREDENTIALS");

        Response unknown = api.post("/api/v1/auth/login", Map.of("email", uniqueEmail(), "password", PASSWORD));
        assertThat(unknown.status().value()).isEqualTo(401);
        assertThat(unknown.string("code")).isEqualTo("INVALID_CREDENTIALS");

        Response login = api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD));
        assertThat(login.status().value()).isEqualTo(200);

        Response me = api.get("/api/v1/me", login.string("accessToken"));
        assertThat(me.status().value()).isEqualTo(200);
        assertThat(me.body()).containsEntry("email", email);
    }

    @Test
    void profileNeedsAValidAccessToken() {
        assertThat(api.get("/api/v1/me", null).status().value()).isEqualTo(401);
        assertThat(api.get("/api/v1/me", "not-a-jwt").status().value()).isEqualTo(401);
    }

    @Test
    void refreshRotatesTokensAndReuseRevokesTheWholeSession() {
        Response signup = signup(uniqueEmail());
        String first = signup.string("refreshToken");

        Response rotated = api.post("/api/v1/auth/refresh", Map.of("refreshToken", first));
        assertThat(rotated.status().value()).isEqualTo(200);
        String second = rotated.string("refreshToken");
        assertThat(second).isNotEqualTo(first);

        Response reuse = api.post("/api/v1/auth/refresh", Map.of("refreshToken", first));
        assertThat(reuse.status().value()).isEqualTo(401);

        Response afterReuse = api.post("/api/v1/auth/refresh", Map.of("refreshToken", second));
        assertThat(afterReuse.status().value())
                .as("the newer token is revoked too once reuse is detected")
                .isEqualTo(401);
    }

    @Test
    void logoutRevokesTheRefreshToken() {
        Response signup = signup(uniqueEmail());
        String refresh = signup.string("refreshToken");

        assertThat(api.post("/api/v1/auth/logout", Map.of("refreshToken", refresh)).status().value())
                .isEqualTo(204);
        assertThat(api.post("/api/v1/auth/refresh", Map.of("refreshToken", refresh)).status().value())
                .isEqualTo(401);
    }

    @Test
    void emailVerificationLinkWorksOnce() {
        String email = uniqueEmail();
        Response signup = signup(email);
        String token = mailer.lastTokenTo(email);

        assertThat(api.post("/api/v1/auth/verify-email", Map.of("token", token)).status().value())
                .isEqualTo(204);
        assertThat(api.get("/api/v1/me", signup.string("accessToken")).body())
                .containsEntry("emailVerified", true);

        Response second = api.post("/api/v1/auth/verify-email", Map.of("token", token));
        assertThat(second.status().value()).isEqualTo(400);
        assertThat(second.string("code")).isEqualTo("INVALID_TOKEN");
    }

    @Test
    void passwordResetChangesPasswordAndSignsOutEverywhere() {
        String email = uniqueEmail();
        Response signup = signup(email);

        assertThat(api.post("/api/v1/auth/forgot-password", Map.of("email", email)).status().value())
                .isEqualTo(202);
        assertThat(api.post("/api/v1/auth/forgot-password", Map.of("email", uniqueEmail())).status().value())
                .as("unknown emails get the same answer")
                .isEqualTo(202);

        String token = mailer.lastTokenTo(email);
        String newPassword = "a brand new passphrase";
        assertThat(api.post("/api/v1/auth/reset-password", Map.of("token", token, "newPassword", newPassword))
                .status().value()).isEqualTo(204);

        assertThat(api.post("/api/v1/auth/refresh", Map.of("refreshToken", signup.string("refreshToken")))
                .status().value()).isEqualTo(401);
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD))
                .status().value()).isEqualTo(401);
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", newPassword))
                .status().value()).isEqualTo(200);
    }

    @Test
    void tooManyWrongPasswordsLockTheAccountFromEveryIpUntilAReset() {
        String email = uniqueEmail();
        signup(email);
        Map<String, String> wrong = Map.of("email", email, "password", "wrong password!");
        for (int i = 0; i < 10; i++) {
            assertThat(new ApiClient(port).post("/api/v1/auth/login", wrong).status().value()).isEqualTo(401);
        }

        Response locked = new ApiClient(port).post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD));
        assertThat(locked.status().value()).isEqualTo(429);
        assertThat(locked.string("code")).isEqualTo("ACCOUNT_LOCKED");

        api.post("/api/v1/auth/forgot-password", Map.of("email", email));
        String newPassword = "a brand new passphrase";
        api.post("/api/v1/auth/reset-password", Map.of("token", mailer.lastTokenTo(email), "newPassword", newPassword));
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", newPassword)).status().value())
                .as("a password reset lifts the lock")
                .isEqualTo(200);
    }

    @Test
    void aCorrectPasswordClearsEarlierFailures() {
        String email = uniqueEmail();
        signup(email);
        Map<String, String> wrong = Map.of("email", email, "password", "wrong password!");
        Map<String, String> right = Map.of("email", email, "password", PASSWORD);
        for (int i = 0; i < 9; i++) {
            api.post("/api/v1/auth/login", wrong);
        }
        assertThat(api.post("/api/v1/auth/login", right).status().value()).isEqualTo(200);
        for (int i = 0; i < 9; i++) {
            api.post("/api/v1/auth/login", wrong);
        }
        assertThat(new ApiClient(port).post("/api/v1/auth/login", right).status().value()).isEqualTo(200);
    }

    @Test
    void profileSettingsCanBeUpdatedAndAreValidated() {
        String access = signup(uniqueEmail()).string("accessToken");

        Response updated = api.patch("/api/v1/me",
                Map.of("displayName", "Sam", "baseCurrency", "usd", "timeZone", "Asia/Dubai", "monthStartDay", 25),
                access);
        assertThat(updated.status().value()).isEqualTo(200);
        assertThat(updated.body()).containsEntry("displayName", "Sam")
                .containsEntry("baseCurrency", "USD")
                .containsEntry("timeZone", "Asia/Dubai")
                .containsEntry("monthStartDay", 25);

        Response badZone = api.patch("/api/v1/me",
                Map.of("displayName", "Sam", "baseCurrency", "INR", "timeZone", "Mars/Olympus", "monthStartDay", 1),
                access);
        assertThat(badZone.string("code")).isEqualTo("INVALID_TIME_ZONE");

        Response badDay = api.patch("/api/v1/me",
                Map.of("displayName", "Sam", "baseCurrency", "INR", "timeZone", "Asia/Kolkata", "monthStartDay", 31),
                access);
        assertThat(badDay.status().value()).isEqualTo(400);
    }

    @Test
    void changingPasswordNeedsTheCurrentOne() {
        Response signup = signup(uniqueEmail());
        String access = signup.string("accessToken");

        Response wrong = api.post("/api/v1/me/password",
                Map.of("currentPassword", "not my password", "newPassword", "another long password"), access);
        assertThat(wrong.string("code")).isEqualTo("WRONG_PASSWORD");

        Response ok = api.post("/api/v1/me/password",
                Map.of("currentPassword", PASSWORD, "newPassword", "another long password"), access);
        assertThat(ok.status().value()).isEqualTo(204);
        assertThat(api.post("/api/v1/auth/refresh", Map.of("refreshToken", signup.string("refreshToken")))
                .status().value()).isEqualTo(401);
    }

    private Response signup(String email) {
        return api.post("/api/v1/auth/signup", Map.of("email", email, "password", PASSWORD, "displayName", "Abdul"));
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }
}
