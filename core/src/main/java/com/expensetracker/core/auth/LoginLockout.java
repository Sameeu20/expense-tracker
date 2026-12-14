package com.expensetracker.core.auth;

import com.expensetracker.core.shared.ApiException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Locks sign-in for one email after too many wrong passwords, whatever IP address the attempts come from.
 * The per-IP rate limit alone cannot stop a slow guessing attack spread over many addresses.
 *
 * <p>Failures are counted in Redis under a hash of the email, in a window that starts at the first failure.
 * Unknown emails are counted too, so a locked response does not reveal whether an account exists. A correct
 * password or a password reset clears the count. If Redis is unreachable, sign-in is allowed (fail open).
 */
@Component
class LoginLockout {

    private static final Logger log = LoggerFactory.getLogger(LoginLockout.class);

    private final StringRedisTemplate redis;
    private final int maxFailures;
    private final Duration window;

    LoginLockout(StringRedisTemplate redis,
            @Value("${app.auth.lockout.max-failures:10}") int maxFailures,
            @Value("${app.auth.lockout.window:15m}") Duration window) {
        this.redis = redis;
        this.maxFailures = maxFailures;
        this.window = window;
    }

    /** Throws when this email has used up its failed attempts for the current window. */
    void checkAllowed(String normalizedEmail) {
        String count = read(normalizedEmail);
        if (count != null && Long.parseLong(count) >= maxFailures) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ACCOUNT_LOCKED",
                    "Too many wrong passwords. Try again in " + window.toMinutes()
                            + " minutes, or reset your password.");
        }
    }

    void recordFailure(String normalizedEmail) {
        String key = key(normalizedEmail);
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1) {
                redis.expire(key, window);
            }
        } catch (RuntimeException e) {
            log.warn("Login lockout unavailable, not counting a failed sign-in: {}", e.getMessage());
        }
    }

    void clear(String normalizedEmail) {
        try {
            redis.delete(key(normalizedEmail));
        } catch (RuntimeException e) {
            log.warn("Login lockout unavailable, could not clear failures: {}", e.getMessage());
        }
    }

    private String read(String normalizedEmail) {
        try {
            return redis.opsForValue().get(key(normalizedEmail));
        } catch (RuntimeException e) {
            log.warn("Login lockout unavailable, allowing sign-in: {}", e.getMessage());
            return null;
        }
    }

    private static String key(String normalizedEmail) {
        return "login-fail:" + SecureTokens.hash(normalizedEmail);
    }
}
