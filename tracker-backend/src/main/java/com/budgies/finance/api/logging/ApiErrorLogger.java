package com.budgies.finance.api.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;

import java.io.Serial;

@Component
public class ApiErrorLogger {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiErrorLogger.class);
    private static final int MAX_CAUSE_DEPTH = 12;

    public void logRequestError(HttpStatusCode status, Throwable exception, String safeMessage) {
        Throwable rootCause = rootCause(exception);
        LoggingEventBuilder event = status.is5xxServerError() ? LOGGER.atError() : LOGGER.atWarn();

        event.addKeyValue("event_type", "api_request_error")
                .addKeyValue("http_status", status.value())
                .addKeyValue("error_type", exception.getClass().getName())
                .addKeyValue("error_message", safeMessage)
                .addKeyValue("root_cause_type", rootCause.getClass().getName())
                .setCause(sanitizedStackTrace(exception, safeMessage, 0))
                .log("API request failed");
    }

    private Throwable rootCause(Throwable exception) {
        Throwable rootCause = exception;
        int depth = 0;
        while (rootCause.getCause() != null && rootCause.getCause() != rootCause && depth < MAX_CAUSE_DEPTH) {
            rootCause = rootCause.getCause();
            depth++;
        }
        return rootCause;
    }

    private Throwable sanitizedStackTrace(Throwable exception, String safeMessage, int depth) {
        Throwable sanitizedCause = null;
        if (exception.getCause() != null && exception.getCause() != exception && depth < MAX_CAUSE_DEPTH) {
            sanitizedCause = sanitizedStackTrace(exception.getCause(), "Cause message redacted.", depth + 1);
        }

        SanitizedLogException sanitized = new SanitizedLogException(
                exception.getClass().getName() + ": " + safeMessage,
                sanitizedCause
        );
        sanitized.setStackTrace(exception.getStackTrace());
        return sanitized;
    }

    private static final class SanitizedLogException extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        private SanitizedLogException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
