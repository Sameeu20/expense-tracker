package com.expensetracker.core.auth;

import com.expensetracker.core.shared.NotFoundException;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Currency;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The auth module's API for other modules. */
@Service
public class UserDirectory {

    private static final ZoneId FALLBACK_ZONE = ZoneId.of("Asia/Kolkata");

    private final UserRepository users;

    UserDirectory(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public UserSettings settings(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User"));
        ZoneId zone;
        try {
            zone = ZoneId.of(user.getTimeZone());
        } catch (DateTimeException e) {
            zone = FALLBACK_ZONE;
        }
        return new UserSettings(user.getId(), Currency.getInstance(user.getBaseCurrency()), zone,
                user.getMonthStartDay());
    }
}
