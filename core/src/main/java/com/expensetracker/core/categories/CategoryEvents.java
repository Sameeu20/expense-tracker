package com.expensetracker.core.categories;

import com.expensetracker.core.auth.UserRegistered;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class CategoryEvents {

    private final CategoryService service;

    CategoryEvents(CategoryService service) {
        this.service = service;
    }

    /** Runs inside the signup transaction, so a new account always has its default categories. */
    @EventListener
    void on(UserRegistered event) {
        service.ensureDefaults(event.userId());
    }
}
