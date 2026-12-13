package com.expensetracker.core.platform;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Small unauthenticated endpoint the web app uses to check that it can reach the API. */
@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

    private final String version;
    private final String defaultCurrency;
    private final String defaultTimeZone;

    public MetaController(
            @Value("${app.version:dev}") String version,
            @Value("${app.defaults.currency:INR}") String defaultCurrency,
            @Value("${app.defaults.time-zone:Asia/Kolkata}") String defaultTimeZone) {
        this.version = version;
        this.defaultCurrency = defaultCurrency;
        this.defaultTimeZone = defaultTimeZone;
    }

    @GetMapping
    public MetaResponse meta() {
        return new MetaResponse("expense-tracker-core", version, defaultCurrency, defaultTimeZone);
    }

    public record MetaResponse(String name, String version, String defaultCurrency, String defaultTimeZone) {
    }
}
