package com.thechasingdream.codertest.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.mapper.UserMapper;
import com.thechasingdream.codertest.model.dto.user.UserLoginRequest;
import com.thechasingdream.codertest.model.dto.user.UpdateNicknameRequest;
import com.thechasingdream.codertest.model.dto.user.UserRegisterRequest;
import com.thechasingdream.codertest.model.entity.User;
import com.thechasingdream.codertest.model.enums.UserRoleEnum;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import com.thechasingdream.codertest.model.vo.UserRankingVO;
import com.thechasingdream.codertest.model.vo.UserVO;
import com.thechasingdream.codertest.service.UserService;
import com.thechasingdream.codertest.utils.AvatarUtils;
import com.thechasingdream.codertest.utils.CsrfUtils;
import com.thechasingdream.codertest.utils.SessionConstants;

import java.util.List;
import java.util.stream.IntStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

/**
 * 用户服务实现
 */
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    /**
     * 盐值，混淆密码
     */
    public static final String SALT = "yupi";

    /**
     * 用户登录态键
     */
    public static final String USER_LOGIN_STATE = SessionConstants.USER_LOGIN_STATE;

    /**
     * 密码编码器（BCrypt，每用户随机盐）
     */
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Transactional
    @Override
    public String userRegister(UserRegisterRequest userRegisterRequest) {
        String username = userRegisterRequest.getUsername();
        String password = userRegisterRequest.getPassword();
        String checkPassword = userRegisterRequest.getCheckPassword();
        String nickname = userRegisterRequest.getNickname();

        // 校验
        if (StrUtil.hasBlank(username, password, checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "参数为空");
        }
        if (username.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户名过短");
        }
        if (password.length() < 8 || checkPassword.length() < 8) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户密码过短");
        }
        // BCrypt 只使用前 72 字节，超长部分会被静默忽略，这里直接拒绝
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "密码过长（最多 72 字节）");
        }
        if (!password.equals(checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "两次输入的密码不一致");
        }

        // 检查是否已存在该用户名
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        long count = this.baseMapper.selectCount(queryWrapper);
        if (count > 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户名已存在");
        }

        // 加密密码（BCrypt，每用户随机盐）
        String encryptPassword = passwordEncoder.encode(password);

        // 插入数据
        User user = new User();
        user.setUsername(username);
        user.setPassword(encryptPassword);
        user.setNickname(StrUtil.isBlank(nickname) ? username : nickname);
        user.setUserRole(UserRoleEnum.USER.getValue()); // 默认角色为普通用户
        user.setSalary(10000); // 默认薪资10000

        boolean saveResult;
        try {
            saveResult = this.save(user);
        } catch (DuplicateKeyException e) {
            // 并发注册同一用户名时，上面的查重在插入前不能保证原子，交给唯一索引兜底
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户名已存在");
        }
        if (!saveResult) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR.getCode(), "注册失败，数据库错误");
        }
        
        // 注册成功后设置默认头像（基于用户ID生成固定头像）
        user.setAvatar(AvatarUtils.getDefaultAvatarByUserId(String.valueOf(user.getId())));
        if (!this.updateById(user)) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR.getCode(), "设置默认头像失败");
        }
        
        return String.valueOf(user.getId());
    }

    @Override
    public UserVO updateNickname(UpdateNicknameRequest updateNicknameRequest, HttpServletRequest request) {
        // 未登录会抛 BusinessException(40100)
        User loginUser = getLoginUser(request);
        String nickname = updateNicknameRequest.getNickname().trim();

        // 单条 UPDATE，本身原子 → 无需 @Transactional
        User update = new User();
        update.setId(loginUser.getId());
        update.setNickname(nickname);
        if (!this.updateById(update)) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR.getCode(), "修改昵称失败");
        }

        // 会话只存 userId，这里更新内存对象用于返回最新昵称
        loginUser.setNickname(nickname);

        return getLoginUserVO(loginUser);
    }

    @Override
    public UserVO userLogin(UserLoginRequest userLoginRequest, HttpServletRequest request) {
        String username = userLoginRequest.getUsername();
        String password = userLoginRequest.getPassword();

        // 校验
        if (StrUtil.hasBlank(username, password)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "参数为空");
        }
        if (username.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户名错误");
        }
        if (password.length() < 8) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "密码错误");
        }

        // 按用户名查用户（BCrypt 盐随机，无法再用密码作为查询条件）
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        User user = this.baseMapper.selectOne(queryWrapper);
        if (user == null) {
            log.info("user login failed, no such username: {}", username);
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户不存在或密码错误");
        }

        // 校验密码：优先 BCrypt；失败再回退旧 MD5，通过则平滑升级为 BCrypt
        if (passwordEncoder.matches(password, user.getPassword())) {
            // BCrypt 校验通过
        } else if (DigestUtil.md5Hex(SALT + password).equals(user.getPassword())) {
            User upgrade = new User();
            upgrade.setId(user.getId());
            upgrade.setPassword(passwordEncoder.encode(password));
            this.updateById(upgrade);
            log.info("用户 {} 密码已从旧 MD5 平滑升级为 BCrypt", user.getId());
        } else {
            log.info("user login failed, password mismatch: {}", username);
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户不存在或密码错误");
        }

        // 防会话固定：登录成功后丢弃旧会话并重新创建（获得新的 Session ID），再写入登录态与 CSRF 令牌
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession newSession = request.getSession(true);
        newSession.setAttribute(USER_LOGIN_STATE, user.getId());
        newSession.setAttribute(SessionConstants.CSRF_TOKEN, CsrfUtils.generateToken());
        return this.getLoginUserVO(user);
    }

    @Override
    public User getLoginUser(HttpServletRequest request) {
        // getSession(false)：未登录请求不创建空会话
        HttpSession session = request.getSession(false);
        Object loginState = session == null ? null : session.getAttribute(USER_LOGIN_STATE);
        if (loginState == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR.getCode(), "未登录");
        }

        // 兼容：新 Session 只存 userId；旧 Session 存的是整个 User 对象
        Long userId;
        if (loginState instanceof User oldUser) {
            userId = oldUser.getId();
        } else if (loginState instanceof Number number) {
            userId = number.longValue();
        } else {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR.getCode(), "未登录");
        }
        if (userId == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR.getCode(), "未登录");
        }

        // 每次取最新（同时实现"防僵尸登录"：用户被删则失效）
        User currentUser = this.getById(userId);
        if (currentUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR.getCode(), "未登录");
        }
        return currentUser;
    }

    @Override
    public UserVO getLoginUserVO(User user) {
        if (user == null) {
            return null;
        }
        UserVO userVO = new UserVO();
        BeanUtils.copyProperties(user, userVO);
        
        // 如果用户没有头像，设置默认头像
        if (StrUtil.isBlank(userVO.getAvatar())) {
            userVO.setAvatar(AvatarUtils.getDefaultAvatarByUserId(String.valueOf(user.getId())));
        }
        
        return userVO;
    }

    @Override
    public boolean userLogout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(USER_LOGIN_STATE) == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR.getCode(), "未登录");
        }
        // 销毁整个会话，而不是仅移除登录属性
        session.invalidate();
        return true;
    }

    @Override
    public boolean updateUserSalary(String userId, int salaryChange) {
        if (StrUtil.isBlank(userId)) {
            return false;
        }
        // 原子更新：salary = GREATEST(salary + change, 0)，避免"读-算-写"并发丢失更新
        UpdateWrapper<User> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", userId);
        updateWrapper.setSql("salary = GREATEST(salary + " + salaryChange + ", 0)");
        return this.update(updateWrapper);
    }

    @Override
    public boolean isAdmin(User user) {
        return user != null && UserRoleEnum.ADMIN.getValue().equals(user.getUserRole());
    }

    @Override
    public void checkAdminAuth(HttpServletRequest request) {
        User user = getLoginUser(request);
        if (!isAdmin(user)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR.getCode(), "无权限访问，仅限管理员");
        }
    }

    @Override
    public List<UserRankingVO> getSalaryRanking(int limit) {
        // 查询薪资排行榜，按薪资降序排列
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("id", "nickname", "avatar", "salary")
                   .orderByDesc("salary", "createTime")
                   .last("LIMIT " + limit);
        
        List<User> users = this.list(queryWrapper);
        
        // 转换为排行榜VO并设置排名
        return IntStream.range(0, users.size())
                .mapToObj(i -> {
                    User user = users.get(i);
                    UserRankingVO rankingVO = new UserRankingVO();
                    BeanUtils.copyProperties(user, rankingVO);
                    rankingVO.setRank(i + 1);
                    
                    // 如果用户没有头像，设置默认头像
                    if (StrUtil.isBlank(rankingVO.getAvatar())) {
                        rankingVO.setAvatar(AvatarUtils.getDefaultAvatarByUserId(String.valueOf(user.getId())));
                    }
                    
                    return rankingVO;
                })
                .toList();
    }
}

