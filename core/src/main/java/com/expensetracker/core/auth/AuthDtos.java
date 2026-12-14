package com.expensetracker.core.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** Request and response bodies of the auth and profile endpoints. */
final class AuthDtos {

    static final int PASSWORD_MIN = 10;
    static final int PASSWORD_MAX = 128;

    private AuthDtos() {
    }

    record SignupRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = PASSWORD_MIN, max = PASSWORD_MAX,
                    message = "must be between 10 and 128 characters") String password,
            @NotBlank @Size(max = 80) String displayName) {
    }

    record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    record RefreshRequest(@NotBlank String refreshToken) {
    }

    record TokenRequest(@NotBlank String token) {
    }

    record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = PASSWORD_MIN, max = PASSWORD_MAX,
                    message = "must be between 10 and 128 characters") String newPassword) {
    }

    /** {@code idToken} is the provider's OpenID Connect ID token; {@code nonce} the value the client sent with it. */
    record OAuthLoginRequest(@NotBlank @Size(max = 8192) String idToken, @NotBlank @Size(max = 256) String nonce) {
    }

    /** {@code password} may be left out only by an account that has none (made through a sign-in provider). */
    record DeleteAccountRequest(String password) {
    }

    record ChangePasswordRequest(
            String currentPassword,
            @NotBlank @Size(min = PASSWORD_MIN, max = PASSWORD_MAX,
                    message = "must be between 10 and 128 characters") String newPassword) {
    }

    record UpdateProfileRequest(
            @NotBlank @Size(max = 80) String displayName,
            @NotBlank @Size(min = 3, max = 3) String baseCurrency,
            @NotBlank @Size(max = 64) String timeZone,
            @Min(1) @Max(28) int monthStartDay) {
    }

    /** Tokens returned by signup, login and refresh. {@code expiresIn} is the access token lifetime in seconds. */
    record TokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken, ProfileResponse user) {
    }

    record ProfileResponse(
            UUID id,
            String email,
            String displayName,
            boolean emailVerified,
            String baseCurrency,
            String timeZone,
            int monthStartDay,
            Instant createdAt,
            boolean hasPassword) {

        static ProfileResponse of(User user) {
            return new ProfileResponse(
                    user.getId(),
                    user.getEmail(),
                    user.getDisplayName(),
                    user.isEmailVerified(),
                    user.getBaseCurrency(),
                    user.getTimeZone(),
                    user.getMonthStartDay(),
                    user.getCreatedAt(),
                    user.hasPassword());
        }
    }
}
