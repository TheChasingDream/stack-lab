package com.thechasingdream.codertest.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.mapper.UserLevelMapper;
import com.thechasingdream.codertest.model.dto.ai.LevelOption;
import com.thechasingdream.codertest.model.dto.ai.ResultReportResponse;
import com.thechasingdream.codertest.model.dto.level.SubmitAnswerRequest;
import com.thechasingdream.codertest.model.entity.Level;
import com.thechasingdream.codertest.model.entity.User;
import com.thechasingdream.codertest.model.entity.UserLevel;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import com.thechasingdream.codertest.model.vo.UserLevelHistoryVO;
import com.thechasingdream.codertest.service.AiQuotaService;
import com.thechasingdream.codertest.service.LevelService;
import com.thechasingdream.codertest.service.RedisLock;
import com.thechasingdream.codertest.service.UserLevelService;
import com.thechasingdream.codertest.service.UserService;
import com.thechasingdream.codertest.service.ai.ResultReportAiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户关卡服务实现
 */
@Service
@Slf4j
public class UserLevelServiceImpl extends ServiceImpl<UserLevelMapper, UserLevel> implements UserLevelService {

    /**
     * 报告生成的最大尝试次数（含首次）。AI 偶发限流或波动时重试一次即可，
     * 再多只会拉长用户等待时间
     */
    private static final int REPORT_MAX_ATTEMPTS = 2;

    /** 单次薪资调整允许的最大绝对值（提示词上限 2000 × 最高薪资系数 1.5） */
    private static final int MAX_ABS_SALARY_CHANGE = 3000;

    /** 提交互斥锁有效期：覆盖 AI 两次尝试（每次读超时 60s）+ 重试间隔 */
    private static final Duration SUBMIT_LOCK_TTL = Duration.ofSeconds(180);

    @Resource
    private LevelService levelService;

    @Resource
    private UserService userService;
    
    @Resource
    private ResultReportAiService resultReportAiService;

    @Resource
    private UserLevelResultSaver userLevelResultSaver;

    @Resource
    private AiQuotaService aiQuotaService;

    @Resource
    private RedisLock redisLock;

    @Override
    public UserLevel submitAnswer(SubmitAnswerRequest submitAnswerRequest, String userId) {
        String levelId = submitAnswerRequest.getLevelId();

        if (StrUtil.isBlank(levelId) || StrUtil.isBlank(userId)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "参数不能为空");
        }

        // 获取关卡信息
        Level level = levelService.getById(levelId);
        if (level == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR.getCode(), "关卡不存在");
        }

        // 获取用户信息
        User user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR.getCode(), "用户不存在");
        }

        // 同一用户同一关卡提交互斥：避免并发请求同时通过查重、重复调用 AI 与扣减额度
        // （数据库唯一索引 uk_userId_levelId 仍在落库阶段兜底）
        String lockKey = "lock:submit:" + user.getId() + ":" + level.getId();
        String lockToken = redisLock.tryLock(lockKey, SUBMIT_LOCK_TTL);
        if (lockToken == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "该关卡正在评分中，请勿重复提交");
        }
        try {
            return submitAnswerLocked(levelId, submitAnswerRequest, userId, level, user);
        } finally {
            redisLock.unlock(lockKey, lockToken);
        }
    }

    private UserLevel submitAnswerLocked(String levelId,
                                         SubmitAnswerRequest submitAnswerRequest,
                                         String userId,
                                         Level level,
                                         User user) {
        // 同一关卡只允许作答一次：报告页会展示全部正确选项，若允许重复提交，
        // 用户可拿正确答案反复提交同一关卡，持续拉高薪资
        long answeredCount = this.count(new QueryWrapper<UserLevel>()
                .eq("userId", user.getId())
                .eq("levelId", level.getId()));
        if (answeredCount > 0) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "该关卡已完成作答，请生成新关卡");
        }

        // 解析关卡选项，并校验用户提交的选项全部属于本关卡（防止任意文本进入提示词）
        List<LevelOption> levelOptions = parseLevelOptions(level.getOptions());
        Set<String> allOptionNames = levelOptions.stream()
                .map(LevelOption::getOptionName)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<String> requestedOptions = submitAnswerRequest.getUserOptions();
        if (requestedOptions == null || requestedOptions.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "作答选项不能为空");
        }
        for (String option : requestedOptions) {
            if (StrUtil.isBlank(option)) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "作答选项不能为空");
            }
            if (!allOptionNames.contains(option)) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "作答选项不属于本关卡，请重新选择");
            }
        }
        // 去重：防止重复选项虚增"已选数量"并污染报告统计
        List<String> userOptions = requestedOptions.stream().distinct().toList();

        log.info("用户 {} 提交关卡 {} 的答案：{}", userId, levelId, userOptions);

        // 1. 提取关卡的正确答案
        List<String> trueOptions = levelOptions.stream()
                .filter(option -> Boolean.TRUE.equals(option.getTrueAnswer()))
                .map(LevelOption::getOptionName)
                .filter(Objects::nonNull)
                .toList();

        // 2. 先在代码里算好三组对照，再连同数量一起喂给模型。
        //    实测模型会自己数错：某次作答实际是"选对 10 项 / 选错 8 项"，
        //    报告里却写成"你选了 7 个合理选项…混入了 5 个"。数量由代码给死，模型只负责措辞。
        Set<String> trueSet = new HashSet<>(trueOptions);
        Set<String> pickedSet = new HashSet<>(userOptions);
        List<String> hitOptions = userOptions.stream().filter(trueSet::contains).distinct().toList();
        List<String> wrongOptions = userOptions.stream().filter(o -> !trueSet.contains(o)).distinct().toList();
        List<String> missedOptions = trueOptions.stream().filter(o -> !pickedSet.contains(o)).toList();

        // 3. 拼接用户消息并调用AI生成详细的结果报告（失败会抛业务异常，不落任何记录）
        // 学习方向必须带上：提示词要求用它调用学习资源工具，缺失时模型只能拿技术关键词去调，
        // 结果落到工具的兜底文案，报告里会出现好几行一模一样的"通用建议"
        String direction = StrUtil.isBlank(level.getDirection()) ? "全栈开发" : level.getDirection();
        String userMessage = String.format("""
                ### 关卡名称
                %s
                
                ## 关卡的需求描述
                %s
                
                ## 用户选择的选项
                %s
                
                ### 本关卡的正确选项
                %s
                
                ### 作答统计（由程序精确统计，reason 字段引用数量时必须与此完全一致，不得自行清点）
                - 用户共选择 %d 项
                - 选对 %d 项：%s
                - 选错 %d 项：%s
                - 漏选 %d 项：%s
                
                ### 用户的学习方向
                %s
                
                ### 用户当前的薪资
                %d
                """, 
                level.getLevelName(),
                level.getLevelDesc(),
                JSONUtil.toJsonStr(userOptions),
                JSONUtil.toJsonStr(trueOptions),
                userOptions.size(),
                hitOptions.size(), JSONUtil.toJsonStr(hitOptions),
                wrongOptions.size(), JSONUtil.toJsonStr(wrongOptions),
                missedOptions.size(), JSONUtil.toJsonStr(missedOptions),
                direction,
                user.getSalary()
            );

        Long userIdLong = Long.valueOf(userId);
        ResultReportResponse aiResponse = generateReportWithRetry(userMessage, userIdLong);

        // 3. 将AI响应转换为UserLevel实体
        UserLevel userLevel = new UserLevel();
        userLevel.setUserId(userIdLong);
        userLevel.setLevelId(Long.valueOf(levelId));
        userLevel.setUserOptions(JSONUtil.toJsonStr(userOptions));
        userLevel.setScore(aiResponse.getScore());
        userLevel.setComment(aiResponse.getComment());
        userLevel.setSalaryChange(aiResponse.getSalaryChange());
        userLevel.setSuggest(aiResponse.getSuggest());
        userLevel.setReason(aiResponse.getReason());
        // 正确选项用关卡里的原始数据，不用 AI 回传的：报告页要靠它与用户选项做逐字比对
        // 来分出"选对/漏选/选错"，AI 一旦改写选项措辞就会让全部正确项退化成"漏选"
        userLevel.setTrueOptions(JSONUtil.toJsonStr(trueOptions));
        userLevel.setStandardAnswer(aiResponse.getStandardAnswer());
        userLevel.setRecommendedQuestions(aiResponse.getRecommendedQuestions());

        // 4. 保存结果 + 更新薪资（同一事务：要么全成功，要么全回滚）
        userLevelResultSaver.saveResultAndAdjustSalary(userLevel, userId, userLevel.getSalaryChange());

        log.info("用户 {} 完成关卡 {}，得分：{}，薪资变化：{}", userId, levelId, 
                userLevel.getScore(), userLevel.getSalaryChange());

        return userLevel;
    }

    /**
     * 调用 AI 生成报告，失败时重试；全部失败则抛业务异常，不写任何记录。
     * <p>
     * 原先的降级会落一条"60 分 / 正确选项为空 / 薪资不变"的假记录：用户无法重试，
     * 历史里还会留下一条看起来像正常作答的"系统维护中"。现在改为直接失败，
     * 前端在提交失败时会保留已选选项，用户可以再次提交。
     */
    private ResultReportResponse generateReportWithRetry(String userMessage, Long userId) {
        Exception lastError = null;
        for (int attempt = 1; attempt <= REPORT_MAX_ATTEMPTS; attempt++) {
            try {
                // 每次实际调用模型前占用一次当日额度（重试同样计数）
                aiQuotaService.consume(userId);
                ResultReportResponse response = resultReportAiService.generateResultReport(userMessage);
                return normalizeReport(response);
            } catch (BusinessException e) {
                // 额度等业务异常不重试，直接上抛
                throw e;
            } catch (Exception e) {
                lastError = e;
                log.warn("AI 生成结果报告第 {}/{} 次失败，异常类型：{}，错误信息：{}",
                        attempt, REPORT_MAX_ATTEMPTS, e.getClass().getName(), truncate(e.getMessage(), 500));
                if (attempt < REPORT_MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(1000L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        log.error("AI 生成结果报告连续 {} 次失败，放弃（不落库）", REPORT_MAX_ATTEMPTS, lastError);
        throw new BusinessException(ErrorCode.OPERATION_ERROR, "报告生成失败，请稍后重试（本次作答未保存，可直接重新提交）");
    }

    /**
     * 校验并规范化 AI 报告：必填字段缺失视为本次生成失败（进入重试），
     * 分数夹到 0-100，薪资变化夹到 ±{@value #MAX_ABS_SALARY_CHANGE}，
     * 避免模型越界输出直接落库、修改用户薪资。
     */
    private ResultReportResponse normalizeReport(ResultReportResponse response) {
        if (response == null) {
            throw new IllegalArgumentException("报告为空");
        }
        if (response.getScore() == null) {
            throw new IllegalArgumentException("报告缺少 score");
        }
        if (response.getSalaryChange() == null) {
            throw new IllegalArgumentException("报告缺少 salaryChange");
        }
        if (StrUtil.isBlank(response.getComment())) {
            throw new IllegalArgumentException("报告缺少 comment");
        }
        if (StrUtil.isBlank(response.getReason())) {
            throw new IllegalArgumentException("报告缺少 reason");
        }
        if (StrUtil.isBlank(response.getStandardAnswer())) {
            throw new IllegalArgumentException("报告缺少 standardAnswer");
        }

        int rawScore = response.getScore();
        int rawSalaryChange = response.getSalaryChange();
        int score = Math.max(0, Math.min(100, rawScore));
        int salaryChange = Math.max(-MAX_ABS_SALARY_CHANGE, Math.min(MAX_ABS_SALARY_CHANGE, rawSalaryChange));
        if (score != rawScore || salaryChange != rawSalaryChange) {
            log.warn("AI 报告数值越界已夹取：score {}→{}，salaryChange {}→{}",
                    rawScore, score, rawSalaryChange, salaryChange);
        }
        response.setScore(score);
        response.setSalaryChange(salaryChange);
        if (response.getSuggest() == null) {
            response.setSuggest("");
        }
        if (response.getRecommendedQuestions() == null) {
            response.setRecommendedQuestions("");
        }
        return response;
    }

    /**
     * 截断过长的异常信息，避免日志被单条撑爆
     */
    private String truncate(String text, int max) {
        if (text == null) {
            return "null";
        }
        return text.length() <= max ? text : text.substring(0, max) + "...(共 " + text.length() + " 字符)";
    }

    /**
     * 解析关卡选项；解析失败说明关卡数据损坏，直接报业务错误而不是按“全错”评分
     */
    private List<LevelOption> parseLevelOptions(String optionsJson) {
        if (StrUtil.isBlank(optionsJson)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "关卡数据异常，无法评分，请生成新关卡");
        }
        try {
            List<LevelOption> options = JSONUtil.toList(optionsJson, LevelOption.class);
            if (options == null || options.isEmpty()) {
                throw new IllegalArgumentException("选项为空");
            }
            return options;
        } catch (Exception e) {
            log.error("解析关卡选项失败：{}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "关卡数据异常，无法评分，请生成新关卡");
        }
    }
    
    @Override
    public Page<UserLevelHistoryVO> getUserLevelHistory(String userId, long current, long pageSize) {
        if (StrUtil.isBlank(userId)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户ID不能为空");
        }
        QueryWrapper<UserLevel> queryWrapper = new QueryWrapper<>();
        // 列表只需要少量字段，不查 standardAnswer / recommendedQuestions 等大文本
        queryWrapper.select("id", "levelId", "score", "salaryChange", "comment", "createTime")
                .eq("userId", userId)
                .orderByDesc("createTime");
        Page<UserLevel> page = this.page(new Page<>(current, pageSize), queryWrapper);

        List<UserLevelHistoryVO> records = page.getRecords().stream()
                .map(UserLevelHistoryVO::from)
                .toList();

        // 回填关卡名称，供历史列表展示真实关卡名
        Set<Long> levelIds = records.stream()
                .map(UserLevelHistoryVO::getLevelId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!levelIds.isEmpty()) {
            // levelName 可能为空，toMap 不接受 null value，需先过滤，避免 NPE
            Map<Long, String> nameMap = levelService.listByIds(levelIds).stream()
                    .filter(level -> level.getLevelName() != null)
                    .collect(Collectors.toMap(Level::getId, Level::getLevelName, (a, b) -> a));
            records.forEach(r -> r.setLevelName(nameMap.get(r.getLevelId())));
        }

        Page<UserLevelHistoryVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(records);
        return voPage;
    }

    @Override
    public Map<String, Object> getUserLevelStats(String userId) {
        if (StrUtil.isBlank(userId)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "用户ID不能为空");
        }
        QueryWrapper<UserLevel> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("COUNT(*) AS totalCount",
                        "COALESCE(AVG(score), 0) AS avgScore",
                        "COALESCE(SUM(salaryChange), 0) AS totalSalaryChange")
                .eq("userId", userId);
        List<Map<String, Object>> rows = this.baseMapper.selectMaps(queryWrapper);
        Map<String, Object> row = rows.isEmpty() ? Map.of() : rows.get(0);

        // 统一成 Integer/Double 数值，避免 COUNT 返回 Long 被全局 Long->String 序列化成字符串
        Map<String, Object> result = new HashMap<>();
        result.put("totalCount", toInt(row.get("totalCount")));
        result.put("avgScore", (int) Math.round(toDouble(row.get("avgScore"))));
        result.put("totalSalaryChange", toInt(row.get("totalSalaryChange")));
        return result;
    }

    private static int toInt(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private static double toDouble(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0;
    }
}

