package com.expensetracker.core.platform;

import java.util.List;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Stops the app from starting outside the {@code dev} profile while a secret still holds one of the
 * placeholder values from the repository (they all contain "change-me"). Anyone who has read this repo
 * knows those values, so a server running with them would accept forged sign-in tokens.
 */
@Component
class SecretsCheck implements InitializingBean {

    static final List<String> SECRETS = List.of("app.auth.jwt-secret", "app.intel.token");

    private final Environment environment;

    SecretsCheck(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        if (environment.acceptsProfiles(Profiles.of("dev"))) {
            return;
        }
        for (String name : SECRETS) {
            String value = environment.getProperty(name, "");
            if (value.isBlank() || value.contains("change-me")) {
                throw new IllegalStateException(name + " is missing or still the development placeholder. "
                        + "Set it to a random value (JWT_SECRET / INTEL_INTERNAL_TOKEN), or run with the dev "
                        + "profile for local development only.");
            }
        }
    }
}
