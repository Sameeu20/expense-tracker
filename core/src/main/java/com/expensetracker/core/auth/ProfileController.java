package com.expensetracker.core.auth;

import com.expensetracker.core.auth.AuthDtos.ChangePasswordRequest;
import com.expensetracker.core.auth.AuthDtos.ProfileResponse;
import com.expensetracker.core.auth.AuthDtos.UpdateProfileRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own profile and settings. */
@RestController
@RequestMapping("/api/v1/me")
class ProfileController {

    private final AuthService auth;

    ProfileController(AuthService auth) {
        this.auth = auth;
    }

    @GetMapping
    ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return auth.profile(userId(jwt));
    }

    @PatchMapping
    ProfileResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return auth.updateProfile(userId(jwt), request);
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
        auth.changePassword(userId(jwt), request.currentPassword(), request.newPassword());
    }

    /** Permanently deletes the account and all of its data. Asks for the password again. */
    @PostMapping("/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthDtos.DeleteAccountRequest request) {
        auth.deleteAccount(userId(jwt), request.password());
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void resendVerification(@AuthenticationPrincipal Jwt jwt) {
        auth.resendVerification(userId(jwt));
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
