package com.thechasingdream.codertest.service.impl;

import com.thechasingdream.codertest.mapper.UserLevelMapper;
import com.thechasingdream.codertest.model.entity.UserLevel;
import com.thechasingdream.codertest.service.UserService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 把"保存闯关结果 + 调整薪资"放进同一事务，保证两者原子性。
 *
 * 独立成 Bean 是为了让 @Transactional 走代理（同类内部自调用不会触发事务）。
 * 这里注入 UserLevelMapper 而非 UserLevelService，是为了避免与 UserLevelServiceImpl 形成循环依赖。
 */
@Service
public class UserLevelResultSaver {

    @Resource
    private UserLevelMapper userLevelMapper;

    @Resource
    private UserService userService;

    @Transactional(rollbackFor = Exception.class)
    public void saveResultAndAdjustSalary(UserLevel userLevel, String userId, int salaryChange) {
        if (userLevelMapper.insert(userLevel) != 1) {
            throw new RuntimeException("保存闯关结果失败");
        }
        if (!userService.updateUserSalary(userId, salaryChange)) {
            throw new RuntimeException("更新用户薪资失败");
        }
    }
}
