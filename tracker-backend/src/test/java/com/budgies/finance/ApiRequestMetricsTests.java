package com.budgies.finance;

import com.budgies.finance.api.metrics.ApiRequestMetricsFilter;
import com.budgies.finance.auth.service.SessionAuthentication;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "management.endpoints.web.exposure.include=health,info,mappings,metrics")
@AutoConfigureMockMvc
class ApiRequestMetricsTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void recordsAndPublishesLoginRequestMetrics() throws Exception {
        long countBefore = timerCount(
                ApiRequestMetricsFilter.LOGIN_REQUESTS_METRIC,
                "method", "POST",
                "status", "401",
                "outcome", "client_error"
        );

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"missing@example.com","password":"Wrong pass 123!"}
                                """))
                .andExpect(status().isUnauthorized());

        assertThat(timerCount(
                ApiRequestMetricsFilter.LOGIN_REQUESTS_METRIC,
                "method", "POST",
                "status", "401",
                "outcome", "client_error"
        )).isEqualTo(countBefore + 1);

        mockMvc.perform(get("/actuator/metrics/{metricName}", ApiRequestMetricsFilter.LOGIN_REQUESTS_METRIC)
                        .param("tag", "method:POST")
                        .param("tag", "status:401")
                        .param("tag", "outcome:client_error"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(ApiRequestMetricsFilter.LOGIN_REQUESTS_METRIC))
                .andExpect(jsonPath("$.measurements").isArray());
    }

    @Test
    void recordsSuccessfulAndRejectedCategoryRequests() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthentication.USER_ID_ATTRIBUTE, UUID.randomUUID());

        long successCountBefore = timerCount(
                ApiRequestMetricsFilter.CATEGORY_REQUESTS_METRIC,
                "method", "GET",
                "status", "200",
                "outcome", "success"
        );
        long rejectedCountBefore = timerCount(
                ApiRequestMetricsFilter.CATEGORY_REQUESTS_METRIC,
                "method", "GET",
                "status", "401",
                "outcome", "client_error"
        );

        mockMvc.perform(get("/api/categories").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isUnauthorized());

        assertThat(timerCount(
                ApiRequestMetricsFilter.CATEGORY_REQUESTS_METRIC,
                "method", "GET",
                "status", "200",
                "outcome", "success"
        )).isEqualTo(successCountBefore + 1);
        assertThat(timerCount(
                ApiRequestMetricsFilter.CATEGORY_REQUESTS_METRIC,
                "method", "GET",
                "status", "401",
                "outcome", "client_error"
        )).isEqualTo(rejectedCountBefore + 1);

        mockMvc.perform(get("/actuator/metrics/{metricName}", ApiRequestMetricsFilter.CATEGORY_REQUESTS_METRIC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(ApiRequestMetricsFilter.CATEGORY_REQUESTS_METRIC))
                .andExpect(jsonPath("$.availableTags[?(@.tag == 'method')]").exists())
                .andExpect(jsonPath("$.availableTags[?(@.tag == 'status')]").exists())
                .andExpect(jsonPath("$.availableTags[?(@.tag == 'outcome')]").exists());
    }

    private long timerCount(String metricName, String... tags) {
        Timer timer = meterRegistry.find(metricName).tags(tags).timer();
        return timer == null ? 0 : timer.count();
    }
}
