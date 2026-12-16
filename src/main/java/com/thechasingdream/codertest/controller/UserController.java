package com.thechasingdream.codertest.controller;

import com.thechasingdream.codertest.model.dto.user.UserLoginRequest;
import com.thechasingdream.codertest.model.dto.user.UpdateNicknameRequest;
import com.thechasingdream.codertest.model.dto.user.UserRegisterRequest;
import com.thechasingdream.codertest.model.entity.User;
import com.thechasingdream.codertest.model.vo.BaseResponse;
import com.thechasingdream.codertest.model.vo.ResultUtils;
import com.thechasingdream.codertest.model.vo.UserVO;
import com.thechasingdream.codertest.service.AuthRateLimiter;
import com.thechasingdream.codertest.service.UserService;
import com.thechasingdream.codertest.utils.CsrfUtils;
import com.thechasingdream.codertest.utils.SessionConstants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * 用户接口
 */
@RestController
@RequestMapping("/user")
@Tag(name = "用户接口")
public class UserController {

    @Resource
    private UserService userService;

    @Resource
    private AuthRateLimiter authRateLimiter;

    @PostMapping("/register")
    @Operation(summary = "用户注册")
    public BaseResponse<String> userRegister(@Valid @RequestBody UserRegisterRequest userRegisterRequest,
                                             HttpServletRequest request) {
        authRateLimiter.checkRegister(AuthRateLimiter.resolveClientIp(request));
        return ResultUtils.success(userService.userRegister(userRegisterRequest));
    }

    @PostMapping("/update-nickname")
    @Operation(summary = "修改昵称")
    public BaseResponse<UserVO> updateNickname(@Valid @RequestBody UpdateNicknameRequest updateNicknameRequest,
                                               HttpServletRequest request) {
        return ResultUtils.success(userService.updateNickname(updateNicknameRequest, request));
    }

    @PostMapping("/login")
    @Operation(summary = "用户登录")
    public BaseResponse<UserVO> userLogin(@Valid @RequestBody UserLoginRequest userLoginRequest, HttpServletRequest request) {
        authRateLimiter.checkLogin(userLoginRequest.getUsername(), AuthRateLimiter.resolveClientIp(request));
        return ResultUtils.success(userService.userLogin(userLoginRequest, request));
    }

    @GetMapping("/current")
    @Operation(summary = "获取当前登录用户")
    public BaseResponse<UserVO> getCurrentUser(HttpServletRequest request) {
        User user = userService.getLoginUser(request);
        return ResultUtils.success(userService.getLoginUserVO(user));
    }

    @GetMapping("/csrf")
    @Operation(summary = "获取当前会话的 CSRF Token")
    public BaseResponse<String> getCsrfToken(HttpServletRequest request) {
        // 未登录会抛 40100；已登录会话必须存在
        userService.getLoginUser(request);
        HttpSession session = request.getSession(false);
        String token = (String) session.getAttribute(SessionConstants.CSRF_TOKEN);
        if (token == null || token.isEmpty()) {
            // 兼容旧会话：令牌缺失时补发
            token = CsrfUtils.generateToken();
            session.setAttribute(SessionConstants.CSRF_TOKEN, token);
        }
        return ResultUtils.success(token);
    }

    @PostMapping("/logout")
    @Operation(summary = "用户注销")
    public BaseResponse<Boolean> userLogout(HttpServletRequest request) {
        return ResultUtils.success(userService.userLogout(request));
    }
}
