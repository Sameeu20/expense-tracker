package com.expensetracker.core.platform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class MetaControllerTest {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new MetaController("test", "INR", "Asia/Kolkata"))
            .build();

    @Test
    void returnsIndianDefaults() throws Exception {
        mvc.perform(get("/api/v1/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("expense-tracker-core"))
                .andExpect(jsonPath("$.defaultCurrency").value("INR"))
                .andExpect(jsonPath("$.defaultTimeZone").value("Asia/Kolkata"));
    }
}
