package com.thechasingdream.codertest.config;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import com.thechasingdream.codertest.utils.CsrfUtils;
import com.thechasingdream.codertest.utils.SessionConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * CSRF 校验拦截器（同步令牌模式）：
 * 对已登录会话的非安全方法（POST/PUT/PATCH/DELETE）校验请求头 X-CSRF-Token 与会话内令牌一致。
 * 登录/注册接口在 WebMvcConfig 中排除；未登录或无会话的请求放行，由业务鉴权返回 40100。
 */
@Component
public class CsrfInterceptor implements HandlerInterceptor {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (SAFE_METHODS.contains(request.getMethod())) {
            return true;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return true;
        }
        Object loginState = session.getAttribute(SessionConstants.USER_LOGIN_STATE);
        if (loginState == null) {
            // 未登录，交给业务层返回 40100
            return true;
        }
        Object expected = session.getAttribute(SessionConstants.CSRF_TOKEN);
        String actual = request.getHeader(CsrfUtils.HEADER_NAME);
        if (!CsrfUtils.matches(expected == null ? null : expected.toString(), actual)) {
            throw new BusinessException(ErrorCode.FORBIDDEN_ERROR.getCode(), "CSRF 校验失败，请刷新页面后重试");
        }
        return true;
    }
}
