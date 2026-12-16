package com.thechasingdream.codertest.service.impl;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.mapper.UserMapper;
import com.thechasingdream.codertest.model.dto.user.UserLoginRequest;
import com.thechasingdream.codertest.model.entity.User;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import com.thechasingdream.codertest.utils.SessionConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会话安全：登录成功轮换会话（防会话固定）、注销销毁会话。
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplAuthTest {

    @Mock
    private UserMapper userMapper;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl();
        ReflectionTestUtils.setField(userService, "baseMapper", userMapper);
    }

    @Test
    void loginRotatesSessionId() {
        User user = new User();
        user.setId(7L);
        user.setUsername("alice");
        user.setPassword(new BCryptPasswordEncoder().encode("password123"));
        when(userMapper.selectOne(any())).thenReturn(user);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession oldSession = mock(HttpSession.class);
        HttpSession newSession = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(oldSession);
        when(request.getSession(true)).thenReturn(newSession);

        UserLoginRequest loginRequest = new UserLoginRequest();
        loginRequest.setUsername("alice");
        loginRequest.setPassword("password123");

        userService.userLogin(loginRequest, request);

        verify(oldSession).invalidate();
        verify(oldSession, never()).setAttribute(any(), any());
        verify(newSession).setAttribute(UserServiceImpl.USER_LOGIN_STATE, 7L);
        verify(newSession).setAttribute(eq(SessionConstants.CSRF_TOKEN), anyString());
    }

    @Test
    void loginCreatesSessionWhenNoneExists() {
        User user = new User();
        user.setId(8L);
        user.setUsername("bobby");
        user.setPassword(new BCryptPasswordEncoder().encode("password123"));
        when(userMapper.selectOne(any())).thenReturn(user);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession newSession = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(null);
        when(request.getSession(true)).thenReturn(newSession);

        UserLoginRequest loginRequest = new UserLoginRequest();
        loginRequest.setUsername("bobby");
        loginRequest.setPassword("password123");

        userService.userLogin(loginRequest, request);

        verify(newSession).setAttribute(UserServiceImpl.USER_LOGIN_STATE, 8L);
        verify(newSession).setAttribute(eq(SessionConstants.CSRF_TOKEN), anyString());
    }

    @Test
    void logoutInvalidatesWholeSession() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(UserServiceImpl.USER_LOGIN_STATE)).thenReturn(1L);

        assertTrue(userService.userLogout(request));

        verify(session).invalidate();
        verify(session, never()).removeAttribute(any());
    }

    @Test
    void logoutWithoutSessionThrowsNotLogin() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(false)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.userLogout(request));

        assertEquals(ErrorCode.NOT_LOGIN_ERROR.getCode(), ex.getCode());
    }
}
