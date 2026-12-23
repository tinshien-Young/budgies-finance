package com.budgies.finance.api.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class ApiRequestMetricsFilter extends OncePerRequestFilter {

    public static final String LOGIN_REQUESTS_METRIC = "finance.login.requests";
    public static final String CATEGORY_REQUESTS_METRIC = "finance.categories.requests";

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String CATEGORY_PATH = "/api/categories";

    private final MeterRegistry meterRegistry;

    public ApiRequestMetricsFilter(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = applicationPath(request);
        return !isLoginPath(path) && !isCategoryPath(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = applicationPath(request);
        Timer.Sample sample = Timer.start(meterRegistry);
        boolean requestFailed = false;

        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException exception) {
            requestFailed = true;
            throw exception;
        } finally {
            int status = requestFailed && response.getStatus() < 400
                    ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR
                    : response.getStatus();
            String metricName = isLoginPath(path) ? LOGIN_REQUESTS_METRIC : CATEGORY_REQUESTS_METRIC;

            sample.stop(Timer.builder(metricName)
                    .description(isLoginPath(path)
                            ? "HTTP requests to the login endpoint"
                            : "HTTP requests to category endpoints")
                    .tag("method", request.getMethod())
                    .tag("status", Integer.toString(status))
                    .tag("outcome", outcome(status))
                    .register(meterRegistry));
        }
    }

    private String applicationPath(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        return contextPath.isEmpty() ? requestUri : requestUri.substring(contextPath.length());
    }

    private boolean isLoginPath(String path) {
        return LOGIN_PATH.equals(path);
    }

    private boolean isCategoryPath(String path) {
        return CATEGORY_PATH.equals(path) || path.startsWith(CATEGORY_PATH + "/");
    }

    private String outcome(int status) {
        if (status < 400) {
            return "success";
        }
        if (status < 500) {
            return "client_error";
        }
        return "server_error";
    }
}
