package com.budgies.finance.api.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

// Plain unit test: ApiErrorLogger only talks to SLF4J, so a Logback ListAppender
// attached directly to its logger lets us assert on the emitted event without
// standing up the full application (that end-to-end path is already covered by
// com.budgies.finance.ErrorLoggingTests).
class ApiErrorLoggerTest {

    private final ApiErrorLogger logger = new ApiErrorLogger();
    private Logger logbackLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        logbackLogger = (Logger) LoggerFactory.getLogger(ApiErrorLogger.class);
        appender = new ListAppender<>();
        appender.start();
        logbackLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logbackLogger.detachAppender(appender);
    }

    @Test
    void logsServerErrorsAtErrorLevel() {
        logger.logRequestError(HttpStatus.INTERNAL_SERVER_ERROR, new IllegalStateException("boom"), "An unexpected error occurred.");

        ILoggingEvent event = onlyEvent();
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
    }

    @Test
    void logsClientErrorsAtWarnLevel() {
        logger.logRequestError(HttpStatus.BAD_REQUEST, new IllegalArgumentException("bad input"), "Validation failed.");

        ILoggingEvent event = onlyEvent();
        assertThat(event.getLevel()).isEqualTo(Level.WARN);
    }

    @Test
    void recordsStructuredFieldsWithTheSanitizedMessageInsteadOfTheRawExceptionMessage() {
        String rawMessageWithSecret = "password=DO_NOT_LOG_ME";
        logger.logRequestError(HttpStatus.INTERNAL_SERVER_ERROR, new IllegalStateException(rawMessageWithSecret), "An unexpected error occurred.");

        ILoggingEvent event = onlyEvent();
        assertThat(keyValue(event, "event_type")).isEqualTo("api_request_error");
        assertThat(keyValue(event, "http_status")).isEqualTo(500);
        assertThat(keyValue(event, "error_type")).isEqualTo(IllegalStateException.class.getName());
        assertThat(keyValue(event, "error_message")).isEqualTo("An unexpected error occurred.");
        assertThat(keyValue(event, "root_cause_type")).isEqualTo(IllegalStateException.class.getName());
        assertThat(event.getThrowableProxy().getMessage()).doesNotContain(rawMessageWithSecret);
    }

    @Test
    void reportsTheDeepestCauseAsTheRootCauseType() {
        Throwable root = new java.io.IOException("socket closed");
        Throwable middle = new RuntimeException("wrapped", root);
        Throwable top = new IllegalStateException("outer", middle);

        logger.logRequestError(HttpStatus.INTERNAL_SERVER_ERROR, top, "An unexpected error occurred.");

        ILoggingEvent event = onlyEvent();
        assertThat(keyValue(event, "error_type")).isEqualTo(IllegalStateException.class.getName());
        assertThat(keyValue(event, "root_cause_type")).isEqualTo(java.io.IOException.class.getName());
    }

    @Test
    void redactsTheMessageOnEveryCauseInTheSanitizedStackTrace() {
        Throwable root = new RuntimeException("root secret");
        Throwable top = new RuntimeException("top secret", root);

        logger.logRequestError(HttpStatus.INTERNAL_SERVER_ERROR, top, "Sanitized top message.");

        ILoggingEvent event = onlyEvent();
        IThrowableProxy proxy = event.getThrowableProxy();
        assertThat(proxy.getMessage()).contains("Sanitized top message.").doesNotContain("top secret");
        assertThat(proxy.getCause().getMessage()).contains("Cause message redacted.").doesNotContain("root secret");
    }

    @Test
    void capsTraversalDepthInsteadOfOverflowingTheStackOnAPathologicallyDeepCauseChain() {
        Throwable exception = new RuntimeException("level-0");
        for (int i = 1; i <= 50; i++) {
            exception = new RuntimeException("level-" + i, exception);
        }

        logger.logRequestError(HttpStatus.INTERNAL_SERVER_ERROR, exception, "An unexpected error occurred.");

        ILoggingEvent event = onlyEvent();
        int sanitizedChainLength = 0;
        IThrowableProxy proxy = event.getThrowableProxy();
        while (proxy != null) {
            sanitizedChainLength++;
            proxy = proxy.getCause();
        }
        // depth 0..12 inclusive (MAX_CAUSE_DEPTH = 12), so the 51-level real chain is truncated to 13.
        assertThat(sanitizedChainLength).isEqualTo(13);
    }

    @Test
    void toleratesASelfReferencingCauseWithoutLoopingForever() {
        Throwable selfCausing = new SelfCausingException("I am my own cause");

        logger.logRequestError(HttpStatus.INTERNAL_SERVER_ERROR, selfCausing, "An unexpected error occurred.");

        ILoggingEvent event = onlyEvent();
        assertThat(keyValue(event, "root_cause_type")).isEqualTo(SelfCausingException.class.getName());
        assertThat(event.getThrowableProxy().getCause()).isNull();
    }

    private ILoggingEvent onlyEvent() {
        assertThat(appender.list).hasSize(1);
        return appender.list.get(0);
    }

    private Object keyValue(ILoggingEvent event, String key) {
        List<KeyValuePair> pairs = event.getKeyValuePairs();
        return pairs.stream()
                .filter(pair -> pair.key.equals(key))
                .map(pair -> pair.value)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No key-value pair named " + key));
    }

    private static final class SelfCausingException extends RuntimeException {
        SelfCausingException(String message) {
            super(message);
        }

        @Override
        public synchronized Throwable getCause() {
            return this;
        }
    }
}
