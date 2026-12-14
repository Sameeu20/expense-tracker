package com.expensetracker.core.auth;

import com.expensetracker.core.auth.AuthDtos.ProfileResponse;
import com.expensetracker.core.auth.AuthDtos.TokenResponse;
import com.expensetracker.core.auth.OneTimeToken.Purpose;
import com.expensetracker.core.shared.ApiException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Currency;
import java.util.Locale;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuthService {

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final OneTimeTokenRepository oneTimeTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final ApplicationEventPublisher events;
    private final AuthProperties properties;
    private final LoginLockout lockout;
    private final UserIdentityRepository identities;
    private final Clock clock;

    /** Compared against when the email is unknown, so a missing account takes as long as a wrong password. */
    private final String dummyHash;

    AuthService(
            UserRepository users,
            RefreshTokenRepository refreshTokens,
            OneTimeTokenRepository oneTimeTokens,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            ApplicationEventPublisher events,
            AuthProperties properties,
            LoginLockout lockout,
            UserIdentityRepository identities,
            Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.oneTimeTokens = oneTimeTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.events = events;
        this.properties = properties;
        this.lockout = lockout;
        this.identities = identities;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode(SecureTokens.newToken());
    }

    @Transactional
    TokenResponse signup(String email, String password, String displayName, String userAgent) {
        String normalized = normalizeEmail(email);
        if (users.existsByEmail(normalized)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists.");
        }
        Instant now = clock.instant();
        User user = users.save(new User(normalized, passwordEncoder.encode(password), displayName.trim(), now));
        events.publishEvent(new UserRegistered(user.getId()));
        sendVerification(user, now);
        return issueTokens(user, UUID.randomUUID(), userAgent, now);
    }

    @Transactional
    TokenResponse login(String email, String password, String userAgent) {
        String normalized = normalizeEmail(email);
        lockout.checkAllowed(normalized);
        User user = users.findByEmail(normalized).orElse(null);
        boolean hasPassword = user != null && user.hasPassword();
        String hash = hasPassword ? user.getPasswordHash() : dummyHash;
        if (!passwordEncoder.matches(password, hash) || !hasPassword) {
            lockout.recordFailure(normalized);
            throw invalidCredentials();
        }
        lockout.clear(normalized);
        return issueTokens(user, UUID.randomUUID(), userAgent, clock.instant());
    }

    /**
     * Signs in with a provider account the verifier has vouched for, creating the user on first use.
     *
     * <p>A provider account that is not linked yet is linked to the user with the same email, but only when the
     * provider says it verified that email. If our copy of that email was never verified, someone else may have
     * registered it with a password of their own (account pre-hijacking), so that password is removed and every
     * session signed out: the real owner keeps the account and can set a password later.
     */
    @Transactional
    TokenResponse loginWithProvider(IdTokenVerifier.VerifiedIdentity identity, String provider, String userAgent) {
        Instant now = clock.instant();
        var linked = identities.findByProviderAndSubject(provider, identity.subject());
        if (linked.isPresent()) {
            UserIdentity existing = linked.get();
            existing.signedIn(identity.email(), now);
            return issueTokens(requireUser(existing.getUserId()), UUID.randomUUID(), userAgent, now);
        }
        if (identity.email() == null || !identity.emailVerified()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PROVIDER_EMAIL_UNVERIFIED",
                    "That account has no verified email address, so it cannot be used to sign in.");
        }
        String email = normalizeEmail(identity.email());
        User user = users.findByEmail(email).orElse(null);
        if (user == null) {
            user = users.save(new User(email, null, displayNameFor(identity, email), now));
            user.markEmailVerified(now);
            events.publishEvent(new UserRegistered(user.getId()));
        } else if (!user.isEmailVerified()) {
            user.changePassword(null, now);
            refreshTokens.revokeAllForUser(user.getId(), now);
            user.markEmailVerified(now);
        }
        identities.save(new UserIdentity(user.getId(), provider, identity.subject(), email, now));
        return issueTokens(user, UUID.randomUUID(), userAgent, now);
    }

    private static String displayNameFor(IdTokenVerifier.VerifiedIdentity identity, String email) {
        String name = identity.name() == null || identity.name().isBlank()
                ? email.substring(0, email.indexOf('@'))
                : identity.name().trim();
        return name.length() > 80 ? name.substring(0, 80) : name;
    }

    /**
     * Rotates a refresh token: the presented token is revoked and a new one issued in the same family.
     * Presenting a token that was already rotated means it leaked, so the whole family is revoked.
     */
    @Transactional(noRollbackFor = ApiException.class)
    TokenResponse refresh(String rawRefreshToken, String userAgent) {
        Instant now = clock.instant();
        RefreshToken token = refreshTokens.findByTokenHash(SecureTokens.hash(rawRefreshToken))
                .orElseThrow(AuthService::invalidRefreshToken);
        if (token.isRevoked()) {
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            throw invalidRefreshToken();
        }
        if (token.isExpired(now)) {
            throw invalidRefreshToken();
        }
        token.revoke(now);
        User user = users.findById(token.getUserId()).orElseThrow(AuthService::invalidRefreshToken);
        return issueTokens(user, token.getFamilyId(), userAgent, now);
    }

    /** Ends the session the refresh token belongs to. Unknown tokens are ignored. */
    @Transactional
    void logout(String rawRefreshToken) {
        refreshTokens.findByTokenHash(SecureTokens.hash(rawRefreshToken))
                .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    @Transactional
    void verifyEmail(String rawToken) {
        Instant now = clock.instant();
        OneTimeToken token = useOneTimeToken(rawToken, Purpose.VERIFY_EMAIL, now);
        users.findById(token.getUserId()).ifPresent(user -> user.markEmailVerified(now));
    }

    @Transactional
    void resendVerification(UUID userId) {
        User user = requireUser(userId);
        if (user.isEmailVerified()) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_VERIFIED", "This email is already verified.");
        }
        sendVerification(user, clock.instant());
    }

    /** Always succeeds from the caller's point of view, so the endpoint does not reveal which emails exist. */
    @Transactional
    void forgotPassword(String email) {
        users.findByEmail(normalizeEmail(email)).ifPresent(user -> {
            Instant now = clock.instant();
            String raw = createOneTimeToken(user, Purpose.RESET_PASSWORD, properties.resetPasswordTtl(), now);
            events.publishEvent(new AuthEvents.PasswordResetRequested(user.getEmail(), user.getDisplayName(), raw));
        });
    }

    /** Sets a new password, signs out every session, and counts as email verification. */
    @Transactional
    void resetPassword(String rawToken, String newPassword) {
        Instant now = clock.instant();
        OneTimeToken token = useOneTimeToken(rawToken, Purpose.RESET_PASSWORD, now);
        User user = requireUser(token.getUserId());
        user.changePassword(passwordEncoder.encode(newPassword), now);
        user.markEmailVerified(now);
        refreshTokens.revokeAllForUser(user.getId(), now);
        lockout.clear(user.getEmail());
    }

    /** An account without a password (made through a sign-in provider) sets its first one without a current one. */
    @Transactional
    void changePassword(UUID userId, String currentPassword, String newPassword) {
        User user = requireUser(userId);
        if (user.hasPassword() && !passwordMatches(currentPassword, user)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_PASSWORD", "The current password is not correct.");
        }
        Instant now = clock.instant();
        user.changePassword(passwordEncoder.encode(newPassword), now);
        refreshTokens.revokeAllForUser(userId, now);
    }

    /**
     * Deletes the account and, through ON DELETE CASCADE, every row that belongs to it. Access tokens already
     * issued stop working within 15 minutes; the user no longer exists for any request made with them.
     */
    @Transactional
    void deleteAccount(UUID userId, String password) {
        User user = requireUser(userId);
        if (user.hasPassword() && !passwordMatches(password, user)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_PASSWORD", "The password is not correct.");
        }
        users.delete(user);
        users.flush();
    }

    @Transactional(readOnly = true)
    ProfileResponse profile(UUID userId) {
        return ProfileResponse.of(requireUser(userId));
    }

    @Transactional
    ProfileResponse updateProfile(UUID userId, AuthDtos.UpdateProfileRequest request) {
        String currency = request.baseCurrency().toUpperCase(Locale.ROOT);
        try {
            Currency.getInstance(currency);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CURRENCY", "Unknown currency code: " + currency);
        }
        String zone = request.timeZone().trim();
        try {
            ZoneId.of(zone);
        } catch (DateTimeException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TIME_ZONE", "Unknown time zone: " + zone);
        }
        User user = requireUser(userId);
        user.updateProfile(request.displayName().trim(), currency, zone, request.monthStartDay(), clock.instant());
        return ProfileResponse.of(user);
    }

    private TokenResponse issueTokens(User user, UUID familyId, String userAgent, Instant now) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenTtl()))
                .claim("email", user.getEmail())
                .claim("scope", "user")
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        String rawRefresh = SecureTokens.newToken();
        refreshTokens.save(new RefreshToken(user.getId(), familyId, SecureTokens.hash(rawRefresh),
                now.plus(properties.refreshTokenTtl()), now, userAgent));

        return new TokenResponse(accessToken, "Bearer", properties.accessTokenTtl().toSeconds(), rawRefresh,
                ProfileResponse.of(user));
    }

    private void sendVerification(User user, Instant now) {
        String raw = createOneTimeToken(user, Purpose.VERIFY_EMAIL, properties.verifyEmailTtl(), now);
        events.publishEvent(new AuthEvents.VerificationRequested(user.getEmail(), user.getDisplayName(), raw));
    }

    private String createOneTimeToken(User user, Purpose purpose, java.time.Duration ttl, Instant now) {
        oneTimeTokens.invalidateOpen(user.getId(), purpose, now);
        String raw = SecureTokens.newToken();
        oneTimeTokens.save(new OneTimeToken(user.getId(), purpose, SecureTokens.hash(raw), now.plus(ttl), now));
        return raw;
    }

    private OneTimeToken useOneTimeToken(String rawToken, Purpose purpose, Instant now) {
        OneTimeToken token = oneTimeTokens.findByTokenHash(SecureTokens.hash(rawToken))
                .filter(t -> t.getPurpose() == purpose && t.isUsable(now))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN",
                        "This link is invalid or has expired."));
        token.markUsed(now);
        return token;
    }

    private boolean passwordMatches(String raw, User user) {
        return raw != null && !raw.isEmpty() && passwordEncoder.matches(raw, user.getPasswordHash());
    }

    private User requireUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNKNOWN_USER", "Account not found."));
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Email or password is incorrect.");
    }

    private static ApiException invalidRefreshToken() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Please sign in again.");
    }
}
