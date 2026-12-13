package com.expensetracker.core.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param jwtSecret      HMAC secret for access tokens, at least 32 bytes
 * @param issuer         {@code iss} claim of access tokens
 * @param accessTokenTtl lifetime of an access token
 * @param refreshTokenTtl lifetime of a refresh token (sliding: each refresh issues a new one)
 * @param verifyEmailTtl lifetime of an email verification link
 * @param resetPasswordTtl lifetime of a password reset link
 * @param webBaseUrl     base URL of the web app, used to build links in emails
 */
@ConfigurationProperties("app.auth")
record AuthProperties(
        String jwtSecret,
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Duration verifyEmailTtl,
        Duration resetPasswordTtl,
        String webBaseUrl) {

    AuthProperties {
        if (jwtSecret == null || jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.auth.jwt-secret must be at least 32 bytes (set JWT_SECRET)");
        }
    }
}
