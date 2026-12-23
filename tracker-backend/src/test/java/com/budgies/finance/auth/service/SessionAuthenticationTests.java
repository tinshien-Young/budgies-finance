package com.budgies.finance.auth.service;

import com.budgies.finance.api.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Plain unit tests: SessionAuthentication only depends on the servlet API, so no Spring context is needed.
class SessionAuthenticationTests {

    private final SessionAuthentication sessionAuthentication = new SessionAuthentication();

    @Test
    void loginInvalidatesAnyExistingSessionBeforeStartingANewOne() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        sessionAuthentication.login(request, UUID.randomUUID());
        MockHttpSession firstSession = (MockHttpSession) request.getSession(false);

        UUID secondUserId = UUID.randomUUID();
        sessionAuthentication.login(request, secondUserId);

        assertThat(firstSession.isInvalid()).isTrue();
        assertThat(sessionAuthentication.requireUserId(request)).isEqualTo(secondUserId);
    }

    @Test
    void requireUserIdReturnsTheStoredUserIdForAValidSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        UUID userId = UUID.randomUUID();
        sessionAuthentication.login(request, userId);

        assertThat(sessionAuthentication.requireUserId(request)).isEqualTo(userId);
    }

    @Test
    void requireUserIdRejectsARequestWithNoSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThatThrownBy(() -> sessionAuthentication.requireUserId(request))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void requireUserIdInvalidatesAndRejectsASessionHoldingSomethingOtherThanAUuid() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthentication.USER_ID_ATTRIBUTE, "not-a-uuid");
        request.setSession(session);

        assertThatThrownBy(() -> sessionAuthentication.requireUserId(request))
                .isInstanceOf(ApiException.class);
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void requireUserIdRejectsARequestWhoseSessionAttributeIsMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true);

        assertThatThrownBy(() -> sessionAuthentication.requireUserId(request))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void requireUserIdRejectsAStaleSessionReferenceThatHasGoneInvalid() {
        MockHttpSession staleSession = new MockHttpSession();
        staleSession.setAttribute(SessionAuthentication.USER_ID_ATTRIBUTE, UUID.randomUUID());
        staleSession.invalidate();
        HttpServletRequest request = new FixedSessionRequest(new MockHttpServletRequest(), staleSession);

        assertThatThrownBy(() -> sessionAuthentication.requireUserId(request))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void logoutDoesNothingWhenThereIsNoSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThatCode(() -> sessionAuthentication.logout(request)).doesNotThrowAnyException();
    }

    @Test
    void logoutInvalidatesAnExistingSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        sessionAuthentication.login(request, UUID.randomUUID());
        MockHttpSession session = (MockHttpSession) request.getSession(false);

        sessionAuthentication.logout(request);

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void logoutIgnoresASessionThatIsAlreadyInvalidated() {
        MockHttpSession alreadyInvalidSession = new MockHttpSession();
        alreadyInvalidSession.invalidate();
        HttpServletRequest request = new FixedSessionRequest(new MockHttpServletRequest(), alreadyInvalidSession);

        assertThatCode(() -> sessionAuthentication.logout(request)).doesNotThrowAnyException();
    }

    // MockHttpServletRequest resets an invalidated session back to null before returning it,
    // which hides the "stale session reference" case a real container can still produce.
    // This wrapper bypasses that reset so the intended catch(IllegalStateException) paths are reachable.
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
