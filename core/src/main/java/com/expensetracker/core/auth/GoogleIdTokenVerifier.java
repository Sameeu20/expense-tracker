package com.expensetracker.core.auth;

import com.expensetracker.core.shared.ApiException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Verifies Google ID tokens: signed with one of Google's published keys, issued by Google, meant for one of our
 * OAuth client ids, not expired, and carrying the nonce our client sent. Disabled when no client id is set.
 */
@Component
class GoogleIdTokenVerifier implements IdTokenVerifier {

    static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final List<String> clientIds;
    private final JwtDecoder decoder;

    @Autowired
    GoogleIdTokenVerifier(
            @Value("${app.auth.google.client-ids:}") String clientIds,
            @Value("${app.auth.google.jwk-set-uri:https://www.googleapis.com/oauth2/v3/certs}") String jwkSetUri) {
        this(parse(clientIds), NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build());
    }

    GoogleIdTokenVerifier(List<String> clientIds, JwtDecoder decoder) {
        this.clientIds = clientIds;
        this.decoder = decoder;
    }

    @Override
    public String provider() {
        return "google";
    }

    boolean enabled() {
        return !clientIds.isEmpty();
    }

    @Override
    public VerifiedIdentity verify(String idToken, String nonce) {
        if (!enabled()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "OAUTH_DISABLED", "Google sign-in is not set up.");
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (JwtException e) {
            throw invalid();
        }
        var result = validator(nonce).validate(jwt);
        if (result.hasErrors()) {
            throw invalid();
        }
        return new VerifiedIdentity(jwt.getSubject(), jwt.getClaimAsString("email"),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")), jwt.getClaimAsString("name"));
    }

    private OAuth2TokenValidator<Jwt> validator(String nonce) {
        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(new JwtTimestampValidator());
        validators.add(new JwtClaimValidator<Object>("iss", iss -> iss != null && ISSUERS.contains(iss.toString())));
        validators.add(new JwtClaimValidator<List<String>>("aud",
                aud -> aud != null && aud.stream().anyMatch(clientIds::contains)));
        validators.add(new JwtClaimValidator<String>("nonce", value -> nonce != null && nonce.equals(value)));
        validators.add(new JwtClaimValidator<String>("sub", sub -> sub != null && !sub.isBlank()));
        return new DelegatingOAuth2TokenValidator<>(validators);
    }

    private static List<String> parse(String clientIds) {
        return Arrays.stream(clientIds.split(","))
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .toList();
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_ID_TOKEN",
                "Google sign-in could not be confirmed. Please try again.");
    }
}
