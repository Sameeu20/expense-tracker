package com.expensetracker.core.reports;

import com.expensetracker.core.reports.ReportDtos.Monthly;
import com.expensetracker.core.reports.ReportDtos.Summary;
import com.expensetracker.core.shared.CurrentUser;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
class ReportController {

    private final ReportService reports;

    ReportController(ReportService reports) {
        this.reports = reports;
    }

    /** Spending by category, by day and by merchant; defaults to the current budget month. */
    @GetMapping("/summary")
    Summary summary(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.summary(CurrentUser.id(jwt), from, to);
    }

    /** Spent and received for each of the last {@code months} budget months, the current one included. */
    @GetMapping("/monthly")
    Monthly monthly(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "6") int months) {
        return reports.monthly(CurrentUser.id(jwt), months);
    }
}
