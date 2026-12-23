package com.budgies.finance.api.logging;

import com.budgies.finance.auth.service.SessionAuthentication;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RequestLoggingContextFilterTest {

    @Mock ApiErrorLogger errorLogger;

    private RequestLoggingContextFilter filter;
    private MockHttpServletResponse response;

    private static final FilterChain NOOP_CHAIN = (req, res) -> { };

    @BeforeEach
    void setUp() {
        filter = new RequestLoggingContextFilter(errorLogger);
        response = new MockHttpServletResponse();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void setsARequestIdHeaderAndAnonymousContextWhenThereIsNoSession() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/widgets");

        filter.doFilter(request, response, NOOP_CHAIN);

        assertThat(response.getHeader(RequestLoggingContextFilter.REQUEST_ID_HEADER)).isNotBlank();
    }

    @Test
    void marksTheRequestAuthenticatedWhenTheSessionHoldsAUserId() throws Exception {
        UUID userId = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/widgets");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthentication.USER_ID_ATTRIBUTE, userId);
        request.setSession(session);
        MdcSnapshot[] captured = new MdcSnapshot[1];
        FilterChain capturingChain = (req, res) -> captured[0] = MdcSnapshot.capture();

        filter.doFilter(request, response, capturingChain);

        assertThat(captured[0].sessionPresent).isEqualTo("true");
        assertThat(captured[0].authenticationState).isEqualTo("authenticated");
        assertThat(captured[0].userId).isEqualTo(userId.toString());
    }

    @Test
    void marksTheRequestAnonymousWhenTheSessionHasNoUserIdAttribute() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/widgets");
        request.setSession(new MockHttpSession());
        MdcSnapshot[] captured = new MdcSnapshot[1];
        FilterChain capturingChain = (req, res) -> captured[0] = MdcSnapshot.capture();

        filter.doFilter(request, response, capturingChain);

        assertThat(captured[0].sessionPresent).isEqualTo("true");
        assertThat(captured[0].authenticationState).isEqualTo("anonymous");
    }

    @Test
    void marksTheRequestAnonymousWhenTheSessionAttributeIsNotAUuid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/widgets");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthentication.USER_ID_ATTRIBUTE, "not-a-uuid");
        request.setSession(session);
        MdcSnapshot[] captured = new MdcSnapshot[1];
        FilterChain capturingChain = (req, res) -> captured[0] = MdcSnapshot.capture();

        filter.doFilter(request, response, capturingChain);

        assertThat(captured[0].authenticationState).isEqualTo("anonymous");
    }

    @Test
    void marksTheRequestAnonymousWhenTheContainerCannotProvideASession() throws Exception {
        HttpServletRequest request = new ThrowingSessionRequest(new MockHttpServletRequest("GET", "/api/widgets"));
        MdcSnapshot[] captured = new MdcSnapshot[1];
        FilterChain capturingChain = (req, res) -> captured[0] = MdcSnapshot.capture();

        filter.doFilter(request, response, capturingChain);

        assertThat(captured[0].sessionPresent).isEqualTo("false");
        assertThat(captured[0].authenticationState).isEqualTo("anonymous");
    }

    @Test
    void marksTheSessionAbsentWhenReadingAStaleSessionAttributeFails() throws Exception {
        MockHttpSession staleSession = new MockHttpSession();
        staleSession.setAttribute(SessionAuthentication.USER_ID_ATTRIBUTE, UUID.randomUUID());
        staleSession.invalidate();
        HttpServletRequest request = new FixedSessionRequest(
                new MockHttpServletRequest("GET", "/api/widgets"), staleSession);
        MdcSnapshot[] captured = new MdcSnapshot[1];
        FilterChain capturingChain = (req, res) -> captured[0] = MdcSnapshot.capture();

        filter.doFilter(request, response, capturingChain);

        assertThat(captured[0].sessionPresent).isEqualTo("false");
        assertThat(captured[0].authenticationState).isEqualTo("anonymous");
    }

    @Test
    void stripsTheContextPathWhenComputingTheUrlPathForLogging() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/app/api/widgets");
        request.setContextPath("/app");
        MdcSnapshot[] captured = new MdcSnapshot[1];
        FilterChain capturingChain = (req, res) -> captured[0] = MdcSnapshot.capture();

        filter.doFilter(request, response, capturingChain);

        assertThat(captured[0].urlPath).isEqualTo("/api/widgets");
    }

    @Test
    void logsAndRethrowsExceptionsThatEscapeTheFilterChainThenClearsTheMdc() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/widgets");
        RuntimeException failure = new RuntimeException("downstream failure");
        FilterChain failingChain = (req, res) -> { throw failure; };

        assertThatThrownBy(() -> filter.doFilter(request, response, failingChain))
                .isSameAs(failure);

        verify(errorLogger).logRequestError(
                HttpStatus.INTERNAL_SERVER_ERROR, failure, "Request failed outside controller exception handling.");
        assertThat(MDC.get(RequestLoggingContextFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    @Test
    void restoresAnyPreExistingMdcContextAfterTheRequestCompletes() throws Exception {
        MDC.put("pre_existing", "value");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/widgets");

        filter.doFilter(request, response, NOOP_CHAIN);

        assertThat(MDC.get("pre_existing")).isEqualTo("value");
        assertThat(MDC.get(RequestLoggingContextFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    private record MdcSnapshot(String sessionPresent, String authenticationState, String userId, String urlPath) {
        static MdcSnapshot capture() {
            return new MdcSnapshot(
                    MDC.get("session_present"),
                    MDC.get("authentication_state"),
                    MDC.get("user_id"),
                    MDC.get("url_path"));
        }
    }

    private static final class ThrowingSessionRequest extends HttpServletRequestWrapper {
        private ThrowingSessionRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public HttpSession getSession(boolean create) {
            throw new IllegalStateException("container cannot provide a session");
        }
    }

    // MockHttpServletRequest resets an invalidated session back to null before returning it,
    // which hides the "stale session reference" case a real container can still produce.
    private static final class FixedSessionRequest extends HttpServletRequestWrapper {
        private final HttpSession session;

        private FixedSessionRequest(HttpServletRequest request, HttpSession session) {
            super(request);
            this.session = session;
        }

        @Override
        public HttpSession getSession(boolean create) {
            return session;
        }
    }
}
