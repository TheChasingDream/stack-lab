package com.thechasingdream.codertest.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.thechasingdream.codertest.model.dto.level.SubmitAnswerRequest;
import com.thechasingdream.codertest.model.entity.UserLevel;
import com.thechasingdream.codertest.model.vo.UserLevelHistoryVO;

import java.util.Map;

/**
 * 用户关卡服务
 */
public interface UserLevelService extends IService<UserLevel> {

    /**
     * 提交答案并生成结果报告
     *
     * @param submitAnswerRequest 提交答案请求
     * @param userId              用户ID
     * @return 结果报告
     */
    UserLevel submitAnswer(SubmitAnswerRequest submitAnswerRequest, String userId);

    /**
     * 分页获取用户闯关历史
     *
     * @param userId   用户ID
     * @param current  当前页
     * @param pageSize 每页大小
     * @return 分页结果
     */
    Page<UserLevelHistoryVO> getUserLevelHistory(String userId, long current, long pageSize);

    /**
     * 获取用户闯关统计（总次数、平均分、薪资总变化）
     *
     * @param userId 用户ID
     * @return 统计 Map
     */
    Map<String, Object> getUserLevelStats(String userId);
}

