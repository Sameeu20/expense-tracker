package com.expensetracker.core.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Mints ID tokens that look like Google's, signed with a test key that the verifier is set up to trust. */
@TestConfiguration(proxyBeanMethods = false)
class GoogleTestTokens {

    static final String CLIENT_ID = "test-client.apps.googleusercontent.com";
    static final RSAKey KEY = generate();

    private static RSAKey generate() {
        try {
            return new RSAKeyGenerator(2048).keyID("test").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    static GoogleIdTokenVerifier verifier() {
        try {
            return new GoogleIdTokenVerifier(List.of(CLIENT_ID),
                    NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).build());
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    @Bean
    @Primary
    GoogleIdTokenVerifier testGoogleIdTokenVerifier() {
        return verifier();
    }

    /** A valid token for this subject and email; {@code overrides} replaces or adds claims. */
    static String token(String subject, String email, String nonce, Map<String, Object> overrides) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer("https://accounts.google.com")
                .subject(subject)
                .audience(List.of(CLIENT_ID))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .claim("email", email)
                .claim("email_verified", true)
                .claim("name", "Test Person")
                .claim("nonce", nonce);
        overrides.forEach(claims::claim);
        var encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(KEY)));
        var header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    static String token(String subject, String email, String nonce) {
        return token(subject, email, nonce, Map.of());
    }
}
