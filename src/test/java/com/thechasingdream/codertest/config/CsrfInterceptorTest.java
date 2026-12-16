package com.thechasingdream.codertest.config;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import com.thechasingdream.codertest.utils.CsrfUtils;
import com.thechasingdream.codertest.utils.SessionConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CsrfInterceptorTest {

    private final CsrfInterceptor interceptor = new CsrfInterceptor();
    private final HttpServletResponse response = mock(HttpServletResponse.class);

    @Test
    void safeMethodsAlwaysPass() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("GET");

        assertTrue(interceptor.preHandle(request, response, new Object()));
    }

    @Test
    void postPassesWithMatchingToken() {
        HttpServletRequest request = mockAuthenticatedRequest("POST", "token-123", "token-123");

        assertTrue(interceptor.preHandle(request, response, new Object()));
    }

    @Test
    void postRejectsMissingToken() {
        HttpServletRequest request = mockAuthenticatedRequest("POST", "token-123", null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(request, response, new Object()));

        assertEquals(ErrorCode.FORBIDDEN_ERROR.getCode(), ex.getCode());
        assertTrue(ex.getMessage().contains("CSRF"), ex.getMessage());
    }

    @Test
    void postRejectsWrongToken() {
        HttpServletRequest request = mockAuthenticatedRequest("POST", "token-123", "other-token");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(request, response, new Object()));

        assertEquals(ErrorCode.FORBIDDEN_ERROR.getCode(), ex.getCode());
    }

    @Test
    void postWithoutSessionPassesThroughToAuth() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getSession(false)).thenReturn(null);

        assertTrue(interceptor.preHandle(request, response, new Object()));
    }

    @Test
    void postWithAnonymousSessionPassesThroughToAuth() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionConstants.USER_LOGIN_STATE)).thenReturn(null);

        assertTrue(interceptor.preHandle(request, response, new Object()));
    }

    private HttpServletRequest mockAuthenticatedRequest(String method, String sessionToken, String headerToken) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getMethod()).thenReturn(method);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(SessionConstants.USER_LOGIN_STATE)).thenReturn(1L);
        when(session.getAttribute(SessionConstants.CSRF_TOKEN)).thenReturn(sessionToken);
        when(request.getHeader(CsrfUtils.HEADER_NAME)).thenReturn(headerToken);
        return request;
    }
}
