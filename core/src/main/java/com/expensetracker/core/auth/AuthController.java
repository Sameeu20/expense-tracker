package com.expensetracker.core.auth;

import com.expensetracker.core.auth.AuthDtos.ForgotPasswordRequest;
import com.expensetracker.core.auth.AuthDtos.LoginRequest;
import com.expensetracker.core.auth.AuthDtos.RefreshRequest;
import com.expensetracker.core.auth.AuthDtos.ResetPasswordRequest;
import com.expensetracker.core.auth.AuthDtos.SignupRequest;
import com.expensetracker.core.auth.AuthDtos.TokenRequest;
import com.expensetracker.core.auth.AuthDtos.TokenResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final AuthService auth;
    private final GoogleIdTokenVerifier google;

    AuthController(AuthService auth, GoogleIdTokenVerifier google) {
        this.auth = auth;
        this.google = google;
    }

    /** Signs in, or signs up on first use, with a Google ID token the client got through OpenID Connect. */
    @PostMapping("/oauth/google")
    TokenResponse google(@Valid @RequestBody AuthDtos.OAuthLoginRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        var identity = google.verify(request.idToken(), request.nonce());
        return auth.loginWithProvider(identity, google.provider(), userAgent);
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    TokenResponse signup(@Valid @RequestBody SignupRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return auth.signup(request.email(), request.password(), request.displayName(), userAgent);
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return auth.login(request.email(), request.password(), userAgent);
    }

    @PostMapping("/refresh")
    TokenResponse refresh(@Valid @RequestBody RefreshRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return auth.refresh(request.refreshToken(), userAgent);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshRequest request) {
        auth.logout(request.refreshToken());
    }

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verifyEmail(@Valid @RequestBody TokenRequest request) {
        auth.verifyEmail(request.token());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        auth.forgotPassword(request.email());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        auth.resetPassword(request.token(), request.newPassword());
    }
}
