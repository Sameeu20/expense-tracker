package com.expensetracker.core.auth;

/** Checks an OpenID Connect ID token from a sign-in provider and returns who it identifies. */
interface IdTokenVerifier {

    /** The provider's name as stored in {@code user_identities.provider}, for example {@code google}. */
    String provider();

    /**
     * @param idToken the ID token the client received from the provider
     * @param nonce   the nonce the client sent to the provider, which the token must carry
     * @throws com.expensetracker.core.shared.ApiException when the token is invalid or the provider is disabled
     */
    VerifiedIdentity verify(String idToken, String nonce);

    /** A provider account as the provider vouches for it. */
    record VerifiedIdentity(String subject, String email, boolean emailVerified, String name) {
    }
}
