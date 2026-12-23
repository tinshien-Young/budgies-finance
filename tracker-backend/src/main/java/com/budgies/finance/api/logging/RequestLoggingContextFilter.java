package com.budgies.finance.api.logging;

import com.budgies.finance.auth.service.SessionAuthentication;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingContextFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-ID";
    public static final String REQUEST_ID_MDC_KEY = "request_id";

    private final ApiErrorLogger errorLogger;

    public RequestLoggingContextFilter(ApiErrorLogger errorLogger) {
        this.errorLogger = errorLogger;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Map<String, String> previousContext = MDC.getCopyOfContextMap();
        String requestId = UUID.randomUUID().toString();

        MDC.put(REQUEST_ID_MDC_KEY, requestId);
        MDC.put("http_method", request.getMethod());
        MDC.put("url_path", applicationPath(request));
        addSessionContext(request);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException exception) {
            errorLogger.logRequestError(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    exception,
                    "Request failed outside controller exception handling."
            );
            throw exception;
        } finally {
            restoreContext(previousContext);
        }
    }

    private void addSessionContext(HttpServletRequest request) {
        HttpSession session;
        try {
            session = request.getSession(false);
        } catch (IllegalStateException exception) {
            MDC.put("session_present", "false");
            MDC.put("authentication_state", "anonymous");
            return;
        }

        MDC.put("session_present", Boolean.toString(session != null));
        if (session == null) {
            MDC.put("authentication_state", "anonymous");
            return;
        }

        try {
            Object userId = session.getAttribute(SessionAuthentication.USER_ID_ATTRIBUTE);
            if (userId instanceof UUID uuid) {
                MDC.put("user_id", uuid.toString());
                MDC.put("authentication_state", "authenticated");
                return;
            }
        } catch (IllegalStateException exception) {
            MDC.put("session_present", "false");
        }
        MDC.put("authentication_state", "anonymous");
    }

    private String applicationPath(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        return contextPath.isEmpty() ? requestUri : requestUri.substring(contextPath.length());
    }

    private void restoreContext(Map<String, String> previousContext) {
        MDC.clear();
        if (previousContext != null) {
            MDC.setContextMap(previousContext);
        }
    }
}
