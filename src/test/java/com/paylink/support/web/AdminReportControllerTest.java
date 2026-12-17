package com.paylink.support.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-28 endpoint: admin only, zeros for a day without payments, exact decimal strings. */
@SpringBootTest
@AutoConfigureMockMvc
class AdminReportControllerTest {

    private static final String TOTALS = "/api/v1/admin/reports/daily-totals";

    @Autowired MockMvc mvc;

    private static MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header("X-Actor-Id", "admin-1").header("X-Actor-Role", "ADMIN");
    }

    @Test
    @DisplayName("Support cannot view the daily totals")
    void supportIs403() throws Exception {
        mvc.perform(
                        get(TOTALS)
                                .header("X-Actor-Id", "support-7")
                                .header("X-Actor-Role", "SUPPORT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A day with no payments shows zero for every total, not an error")
    void emptyDayShowsZeros() throws Exception {
        mvc.perform(asAdmin(get(TOTALS).param("date", "2026-12-12")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-12"))
                .andExpect(jsonPath("$.completedCount").value(0))
                .andExpect(jsonPath("$.completedAmount").value("0.00"))
                .andExpect(jsonPath("$.feesEarned").value("0.00"))
                .andExpect(jsonPath("$.commissionsPaid").value("0.00"))
                .andExpect(jsonPath("$.failuresPerBiller").isEmpty());
    }

    @Test
    @DisplayName("Without a date the totals of today are shown")
    void defaultsToToday() throws Exception {
        mvc.perform(asAdmin(get(TOTALS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").exists());
    }

    @Test
    @DisplayName("A date that is not a date returns 400")
    void badDateIs400() throws Exception {
        mvc.perform(asAdmin(get(TOTALS).param("date", "12-12-2026")))
                .andExpect(status().isBadRequest());
    }
}
