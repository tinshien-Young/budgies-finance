package com.budgies.finance;

import com.budgies.finance.api.logging.RequestLoggingContextFilter;
import com.budgies.finance.auth.service.SessionAuthentication;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "management.endpoints.web.exposure.include=health,info,mappings,metrics",
        "management.endpoints.web.exposure.exclude=logfile,loggers,env,configprops,heapdump,threaddump"
})
@AutoConfigureMockMvc
@Import(ErrorLoggingTests.FailingController.class)
class ErrorLoggingTests {

    private static final Path LOG_FILE = Path.of("build", "test-logs", "finance-tracker.json.log");
    private static final String SECRET_MARKER = "DO_NOT_LOG_PASSWORD_MARKER";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void persistsUnhandledExceptionWithRequestContextWithoutExposingItToTheUser() throws Exception {
        UUID userId = UUID.randomUUID();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthentication.USER_ID_ATTRIBUTE, userId);

        MvcResult result = mockMvc.perform(get("/api/test/logging/failure").session(session))
                .andExpect(status().isInternalServerError())
                .andExpect(header().exists(RequestLoggingContextFilter.REQUEST_ID_HEADER))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andReturn();

        String requestId = result.getResponse().getHeader(RequestLoggingContextFilter.REQUEST_ID_HEADER);
        JsonNode log = awaitLogEntry(requestId);

        assertThat(log.path("@timestamp").asText()).isNotBlank();
        assertThat(log.path("log").path("level").asText()).isEqualTo("ERROR");
        assertThat(log.path("event_type").asText()).isEqualTo("api_request_error");
        assertThat(log.path("http_status").asInt()).isEqualTo(500);
        assertThat(log.path("error_type").asText()).isEqualTo(IllegalStateException.class.getName());
        assertThat(log.path("error_message").asText()).isEqualTo("An unexpected error occurred.");
        assertThat(log.path("request_id").asText()).isEqualTo(requestId);
        assertThat(log.path("http_method").asText()).isEqualTo("GET");
        assertThat(log.path("url_path").asText()).isEqualTo("/api/test/logging/failure");
        assertThat(log.path("user_id").asText()).isEqualTo(userId.toString());
        assertThat(log.path("session_present").asText()).isEqualTo("true");
        assertThat(log.path("authentication_state").asText()).isEqualTo("authenticated");
        assertThat(log.path("error").path("stack_trace").asText())
                .contains("FailingController.fail")
                .doesNotContain(SECRET_MARKER);
        assertThat(result.getResponse().getContentAsString()).doesNotContain("FailingController", SECRET_MARKER);
    }

    @Test
    void redactsRejectedPasswordValuesFromHandledValidationLogs() throws Exception {
        String rejectedPassword = SECRET_MARKER + "x".repeat(140);
        String requestBody = objectMapper.writeValueAsString(Map.of(
                "email", "logging@example.com",
                "password", rejectedPassword
        ));

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(header().exists(RequestLoggingContextFilter.REQUEST_ID_HEADER))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andReturn();

        String requestId = result.getResponse().getHeader(RequestLoggingContextFilter.REQUEST_ID_HEADER);
        JsonNode log = awaitLogEntry(requestId);

        assertThat(log.path("log").path("level").asText()).isEqualTo("WARN");
        assertThat(log.path("error_type").asText())
                .isEqualTo("org.springframework.web.bind.MethodArgumentNotValidException");
        assertThat(log.path("http_method").asText()).isEqualTo("POST");
        assertThat(log.path("url_path").asText()).isEqualTo("/api/auth/login");
        assertThat(log.path("authentication_state").asText()).isEqualTo("anonymous");
        assertThat(log.path("error").path("stack_trace").asText()).isNotBlank();
        assertThat(log.toString()).doesNotContain(SECRET_MARKER, rejectedPassword);
        assertThat(result.getResponse().getContentAsString()).doesNotContain(SECRET_MARKER, rejectedPassword);
    }

    @Test
    void doesNotExposeLogFilesThroughApplicationEndpoints() throws Exception {
        mockMvc.perform(get("/actuator/logfile"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/logs/finance-tracker.json.log"))
                .andExpect(status().isNotFound());
    }

    private JsonNode awaitLogEntry(String requestId) throws Exception {
        for (int attempt = 0; attempt < 40; attempt++) {
            JsonNode logEntry = findLogEntry(requestId);
            if (logEntry != null) {
                return logEntry;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No structured log entry was written for request " + requestId);
    }

    private JsonNode findLogEntry(String requestId) throws IOException {
        if (!Files.exists(LOG_FILE)) {
            return null;
        }
        try (Stream<String> lines = Files.lines(LOG_FILE)) {
            return lines.map(this::parseLogLine)
                    .filter(node -> node != null && requestId.equals(node.path("request_id").asText()))
                    .findFirst()
                    .orElse(null);
        }
    }

    private JsonNode parseLogLine(String line) {
        try {
            return objectMapper.readTree(line);
        } catch (IOException exception) {
            return null;
        }
    }

    @RestController
    static class FailingController {

        @GetMapping("/api/test/logging/failure")
        void fail() {
            throw new IllegalStateException(SECRET_MARKER);
        }
    }
}
