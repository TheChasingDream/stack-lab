package com.thechasingdream.codertest.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.dto.level.GenerateLevelRequest;
import com.thechasingdream.codertest.model.entity.Level;
import com.thechasingdream.codertest.model.entity.User;
import com.thechasingdream.codertest.model.enums.LearningDirectionEnum;
import com.thechasingdream.codertest.model.enums.LevelPriorityEnum;
import com.thechasingdream.codertest.model.vo.BaseResponse;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import com.thechasingdream.codertest.model.vo.LevelVO;
import com.thechasingdream.codertest.model.vo.ResultUtils;
import com.thechasingdream.codertest.service.AiRateLimiter;
import com.thechasingdream.codertest.service.LevelService;
import com.thechasingdream.codertest.service.UserService;
import com.thechasingdream.codertest.service.ai.LevelStreamingAiService;
import com.thechasingdream.codertest.service.ai.SceneCategoryPool;
import com.thechasingdream.codertest.utils.PageUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 关卡接口
 */
@RestController
@RequestMapping("/level")
@Tag(name = "关卡接口")
public class LevelController {

    private static final Logger log = LoggerFactory.getLogger(LevelController.class);

    /**
     * 流式结束标记：前端据此判定"已完整输出"，与"连接被中途掐断"区分开
     */
    public static final String STREAM_END = "[[STREAM_END]]";

    /**
     * 流式异常标记：前端据此判定"生成失败"
     */
    public static final String STREAM_ERROR = "[[STREAM_ERROR]]";

    /** 用户薪资为空时的兜底值 */
    private static final int DEFAULT_SALARY = 10000;

    @Resource
    private LevelService levelService;

    @Resource
    private UserService userService;

    @Resource
    private AiRateLimiter aiRateLimiter;

    @Resource
    private LevelStreamingAiService levelStreamingAiService;

    @PostMapping("/generate")
    @Operation(summary = "生成关卡")
    public BaseResponse<LevelVO> generateLevel(@RequestBody GenerateLevelRequest generateLevelRequest,
                                               HttpServletRequest request) {
        User user = userService.getLoginUser(request);
        String direction = normalizeDirection(generateLevelRequest.getDirection());
        aiRateLimiter.check(user.getId());

        // 薪资以服务端用户记录为准，忽略客户端传入值，避免伪造高薪影响难度与提示词
        Integer salary = user.getSalary() != null ? user.getSalary() : DEFAULT_SALARY;
        // 讲解非空时关卡跟随讲解的场景，不再随机指定场景类别（用户已看到预告，必须兑现）
        Level level = levelService.generateLevel(salary, direction, generateLevelRequest.getExplanation());
        return ResultUtils.success(LevelVO.from(level));
    }

    @PostMapping(value = "/generate/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "AI 实时讲解（流式 SSE）")
    public Flux<String> generateLevelStream(@RequestBody GenerateLevelRequest generateLevelRequest,
                                            HttpServletRequest request) {
        User user = userService.getLoginUser(request);
        String d = normalizeDirection(generateLevelRequest.getDirection());
        aiRateLimiter.check(user.getId());
        Integer s = user.getSalary() != null ? user.getSalary() : DEFAULT_SALARY;
        // 讲解也要指定场景：模型对"Java后端开发"的先验就是电商，
        // 不约束的话连续多次讲解都设计电商场景，而讲解又决定关卡场景（见 generateLevel）
        String scene = SceneCategoryPool.pick();
        log.info("AI 讲解，用户：{}，薪资：{}，方向：{}，指定场景：{}", user.getId(), s, d, scene);
        String userMessage = "当前薪资：" + s + "，学习方向：" + d + "\n本次指定的场景类别：" + scene;
        return levelStreamingAiService.stream(userMessage)
                // 末尾补结束标记，前端才能区分"完整输出"与"连接被掐断"
                .concatWith(Mono.just(STREAM_END))
                // 响应已开始后异常无法再走全局异常处理器，这里转成标记事件回传
                .onErrorResume(e -> {
                    log.error("AI 流式讲解失败, userId={}", user.getId(), e);
                    return Flux.just(STREAM_ERROR);
                });
    }

    /**
     * 空白方向默认全栈开发；非空白必须是 LearningDirectionEnum 中的合法方向，
     * 防止任意文本（含超长内容）进入提示词或落库为 level.direction。
     */
    private String normalizeDirection(String direction) {
        if (direction == null || direction.isBlank()) {
            return LearningDirectionEnum.FULL_STACK.getValue();
        }
        String trimmed = direction.trim();
        if (LearningDirectionEnum.getEnumByValue(trimmed) == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), "不支持的学习方向");
        }
        return trimmed;
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取关卡详情")
    public BaseResponse<LevelVO> getLevelById(@PathVariable String id) {
        Level level = levelService.getById(id);
        if (level == null) {
            return ResultUtils.error(40400, "关卡不存在");
        }
        return ResultUtils.success(LevelVO.from(level));
    }

    @GetMapping("/featured")
    @Operation(summary = "分页获取精选关卡列表")
    public BaseResponse<Page<LevelVO>> getFeaturedLevels(@RequestParam(defaultValue = "1") long current,
                                                         @RequestParam(defaultValue = "10") long pageSize) {
        QueryWrapper<Level> queryWrapper = new QueryWrapper<>();
        queryWrapper.ge("priority", LevelPriorityEnum.FEATURED.getValue());
        queryWrapper.orderByDesc("priority", "createTime");

        long safeCurrent = PageUtils.normalizeCurrent(current);
        long safePageSize = PageUtils.normalizePageSize(pageSize);
        Page<Level> levelPage = levelService.page(new Page<>(safeCurrent, safePageSize), queryWrapper);
        Page<LevelVO> voPage = new Page<>(levelPage.getCurrent(), levelPage.getSize(), levelPage.getTotal());
        voPage.setRecords(levelPage.getRecords().stream().map(LevelVO::from).toList());
        return ResultUtils.success(voPage);
    }
}
