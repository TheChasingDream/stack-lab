package com.thechasingdream.codertest.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.mapper.LevelMapper;
import com.thechasingdream.codertest.model.dto.ai.LevelGenerationResponse;
import com.thechasingdream.codertest.model.dto.ai.LevelOption;
import com.thechasingdream.codertest.model.entity.Level;
import com.thechasingdream.codertest.model.enums.LearningDirectionEnum;
import com.thechasingdream.codertest.model.enums.LevelPriorityEnum;
import com.thechasingdream.codertest.service.AiQuotaService;
import com.thechasingdream.codertest.service.LevelService;
import com.thechasingdream.codertest.service.ai.LevelGenerationAiService;
import com.thechasingdream.codertest.service.ai.SceneCategoryPool;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 关卡服务实现
 */
@Service
@Slf4j
public class LevelServiceImpl extends ServiceImpl<LevelMapper, Level> implements LevelService {

    @Resource
    private LevelGenerationAiService levelGenerationAiService;

    @Resource
    private AiQuotaService aiQuotaService;

    @Resource
    private SceneCategoryPool sceneCategoryPool;

    /**
     * 生成关卡的最大尝试次数。
     * <p>
     * 选项数量与正确项比例由 {@link #trimOptions} 在代码里裁剪保证，不再依赖模型守规矩；
     * 这里重试只用于结构性问题（选项为空、正确项/干扰项太少、关卡名与近期重复）。
     */
    private static final int MAX_ATTEMPTS = 3;

    /**
     * 裁剪后的选项总数下限。
     * <p>
     * 历史数据：单关 48-56 个选项、正确项 18-31 个，而用户实际只选 1-7 项，
     * 漏选不扣分 —— 结果是大量无效阅读，以及"漏选了 14 项"这种压迫感。
     * 降到 24-30 个后，正确项约 8-10 个，与用户的实际选择量级匹配。
     */
    private static final int TRIM_MIN_OPTIONS = 24;
    /** 裁剪后的选项总数上限 */
    private static final int TRIM_MAX_OPTIONS = 30;
    /** 裁剪后的目标正确项比例 */
    private static final double TRIM_TARGET_TRUE_RATIO = 0.35;
    /** 裁剪后正确项比例的允许下限 */
    private static final double TRIM_MIN_TRUE_RATIO = 0.30;
    /** 裁剪后正确项比例的允许上限 */
    private static final double TRIM_MAX_TRUE_RATIO = 0.40;

    /** 模型至少要给出这么多正确项，否则裁剪后凑不出合理比例 */
    private static final int MIN_TRUE_OPTIONS = 8;
    /** 模型至少要给出这么多干扰项 */
    private static final int MIN_FALSE_OPTIONS = 14;

    /** 近期关卡名去重时回看的条数 */
    private static final int RECENT_LEVEL_LIMIT = 10;

    /**
     * 讲解文本的长度上限（字符）。
     * <p>
     * 讲解提示词要求 300-500 字，正常不会超。设上限是为了防止异常长文本
     * 挤占生成关卡的上下文，导致选项质量下降。
     */
    private static final int MAX_EXPLANATION_LENGTH = 2000;

    private static final ThreadLocalRandom RANDOM = ThreadLocalRandom.current();

    @Override
    public Level generateLevel(Long userId, Integer salary, String direction, String explanation) {
        if (salary == null) {
            salary = 10000;
        }
        // 如果没有指定学习方向，默认为全栈开发
        if (direction == null || direction.trim().isEmpty()) {
            direction = LearningDirectionEnum.FULL_STACK.getValue();
        }

        // 讲解过长或为空白时按"没看过讲解"处理，避免把无意义文本塞进提示词
        String hint = (explanation == null || explanation.isBlank()) ? null : explanation.trim();
        if (hint != null && hint.length() > MAX_EXPLANATION_LENGTH) {
            log.warn("讲解长度 {} 超过上限 {}，截断后使用", hint.length(), MAX_EXPLANATION_LENGTH);
            hint = hint.substring(0, MAX_EXPLANATION_LENGTH);
        }

        log.info("开始生成关卡，用户薪资：{}，学习方向：{}，是否跟随讲解：{}",
                salary, direction, hint != null);

        try {
            // 有讲解时场景由讲解决定（用户已经看到预告，必须兑现）；
            // 没有讲解时才随机指定场景，避免模型总是扎堆在同一场景
            String scene = hint != null ? null : sceneCategoryPool.pick();
            List<String> recentNames = listRecentLevelNames(direction);

            LevelGenerationResponse aiResponse = null;
            LevelGenerationResponse lastCandidate = null;
            String rejectReason = null;

            for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                // 每次实际调用模型前占用一次当日额度（重试同样计数）
                aiQuotaService.consume(userId);
                String userMessage = buildUserMessage(salary, direction, scene, hint, recentNames, rejectReason);
                LevelGenerationResponse candidate = levelGenerationAiService.generateLevel(userMessage);
                lastCandidate = candidate;

                String problem = validate(candidate, recentNames);
                if (problem == null) {
                    aiResponse = candidate;
                    break;
                }

                rejectReason = problem;
                log.warn("关卡生成第 {}/{} 次未达标，原因：{}，关卡名：{}",
                        attempt, MAX_ATTEMPTS, problem, candidate == null ? null : candidate.getLevelName());
            }

            if (aiResponse == null) {
                // 多次都不达标：采用最后一次结果，而不是再调一次或直接失败——
                // 题目质量不完美可以接受，让用户答不了题更糟；再多调一次也大概率同样不达标，
                // 只会拖长等待（前端该接口超时 300s）
                aiResponse = lastCandidate;
                log.warn("关卡连续 {} 次未达标，采用最后一次结果（未达标原因：{}）", MAX_ATTEMPTS, rejectReason);
            }

            if (aiResponse == null || aiResponse.getOptions() == null || aiResponse.getOptions().isEmpty()) {
                throw new IllegalStateException("AI 返回的关卡没有选项");
            }

            // 选项数量与正确项比例由代码裁剪保证，不依赖模型守规矩。
            // 裁剪只做"删除"，从不翻转 trueAnswer，因此不会把正确项变成干扰项。
            List<LevelOption> trimmed = trimOptions(aiResponse.getOptions());
            if (trimmed == null) {
                log.warn("选项裁剪失败（正确项或干扰项不足），保留模型原始选项，共 {} 个", aiResponse.getOptions().size());
            } else {
                aiResponse.setOptions(trimmed);
            }

            // 将AI响应转换为Level实体
            Level level = new Level();
            level.setLevelName(capLength(aiResponse.getLevelName().trim(), 200));
            level.setLevelDesc(aiResponse.getLevelDesc());
            level.setOptions(JSONUtil.toJsonStr(aiResponse.getOptions())); // 将选项列表转换为JSON字符串
            level.setDifficulty(normalizeDifficulty(aiResponse.getDifficulty(), salary));
            level.setTargetSalary(aiResponse.getTargetSalary() != null ? aiResponse.getTargetSalary() : salary);
            level.setDirection(direction); // 设置学习方向
            level.setPriority(LevelPriorityEnum.NORMAL.getValue()); // 默认优先级为普通
            
            // 保存到数据库
            boolean saveResult = this.save(level);
            if (!saveResult) {
                throw new RuntimeException("保存关卡失败");
            }
            
            log.info("关卡生成成功，关卡ID：{}，关卡名称：{}，学习方向：{}，场景：{}，选项 {} 个（正确项 {} 个）",
                    level.getId(), level.getLevelName(), direction,
                    scene != null ? scene : "跟随讲解",
                    aiResponse.getOptions().size(),
                    aiResponse.getOptions().stream().filter(o -> Boolean.TRUE.equals(o.getTrueAnswer())).count());
            return level;
            
        } catch (BusinessException e) {
            // 额度/参数等业务异常直接上抛，不能降级成看似成功的临时关卡
            throw e;
        } catch (Exception e) {
            log.error("AI生成关卡失败，用户薪资：{}，学习方向：{}，错误信息：{}", salary, direction, e.getMessage(), e);

            // 降级处理：返回临时关卡，但【不落库】，避免污染 level 表
            Level fallbackLevel = createFallbackLevel(salary, direction);
            log.warn("AI 不可用，返回临时关卡（未入库）");
            return fallbackLevel;
        }
    }
    
    /**
     * 拼接用户消息：带上指定场景或已展示的讲解、近期关卡名，以及上一次未达标的原因（让模型知道要改什么）。
     *
     * @param scene        本次指定的场景类别；跟随讲解时为 null
     * @param explanation  用户已看过的讲解全文；没有讲解时为 null
     */
    private String buildUserMessage(Integer salary, String direction, String scene,
                                    String explanation, List<String> recentNames, String rejectReason) {
        StringBuilder sb = new StringBuilder();
        sb.append("当前薪资：").append(salary).append("\n");
        sb.append("学习方向：").append(direction).append("\n");

        if (explanation != null) {
            sb.append("""
                    
                    ## 用户已经看过的讲解（关卡必须与它一致）
                    下面是用户生成关卡前看到的 AI 讲解，讲解里已经承诺了要考察的业务场景与技术约束。
                    你生成的关卡必须与讲解中的场景、业务背景、技术栈约束保持一致，不得换成别的场景。
                    讲解里提到的"不引入 XX""基于现有 XX 技术栈"这类约束，关卡描述里要体现出来。
                    
                    %s
                    """.formatted(explanation));
        } else if (scene != null) {
            sb.append("本次指定的场景类别：").append(scene).append("\n");
        }

        if (recentNames != null && !recentNames.isEmpty()) {
            sb.append("近期已生成过的关卡名称（不得重复或高度相似）：\n");
            recentNames.forEach(name -> sb.append("- ").append(name).append("\n"));
        }

        if (rejectReason != null) {
            sb.append("\n上一次生成未达标的原因（本次必须修正）：").append(rejectReason).append("\n");
        }
        return sb.toString();
    }

    /**
     * 校验生成的关卡结构是否可用，返回问题描述；可用返回 null。
     * <p>
     * 这里只管"能不能裁剪出合格题目"，不管数量与比例——那两项由 {@link #trimOptions}
     * 在代码里保证。原先这里校验 45-65 个选项 + 28%-42% 正确率，实测三次重试全部落空
     * （模型给出的正确率在 32%-58% 之间随机分布），最后只能兜底采用不合规的结果。
     */
    private String validate(LevelGenerationResponse response, List<String> recentNames) {
        if (response == null || response.getOptions() == null || response.getOptions().isEmpty()) {
            return "选项列表为空";
        }

        String name = response.getLevelName();
        if (name == null || name.isBlank()) {
            return "关卡名称为空";
        }
        if (response.getLevelDesc() == null || response.getLevelDesc().isBlank()) {
            return "关卡需求描述为空";
        }
        if (response.getDifficulty() == null || response.getDifficulty().isBlank()) {
            return "难度等级为空";
        }
        if (recentNames != null && recentNames.stream().anyMatch(recent -> isSimilar(recent, name))) {
            return "关卡名称与近期关卡重复或高度相似：" + name;
        }

        long trueCount = response.getOptions().stream()
                .filter(option -> Boolean.TRUE.equals(option.getTrueAnswer()))
                .count();
        long falseCount = response.getOptions().size() - trueCount;

        if (trueCount < MIN_TRUE_OPTIONS) {
            return "正确选项只有 " + trueCount + " 个，少于 " + MIN_TRUE_OPTIONS + " 个，裁剪后凑不出合理比例";
        }
        if (falseCount < MIN_FALSE_OPTIONS) {
            return "干扰项只有 " + falseCount + " 个，少于 " + MIN_FALSE_OPTIONS + " 个，题目没有区分度";
        }

        return null;
    }

    /**
     * 把模型给出的选项裁剪到目标数量与正确项比例。
     * <p>
     * <b>只删除、从不翻转 trueAnswer</b>：删掉一个正确项只是让题目少一个正确答案，
     * 删掉一个干扰项只是让题目简单一点，都不会产生"把正确项标成干扰项"这种语义错误。
     * <p>
     * 数量不足时保留全部（无法凭空造选项），比例不达标时优先调整数量来迁就比例——
     * 比例失衡比选项偏少更影响答题体验。
     *
     * @return 裁剪后的选项；正确项或干扰项太少无法裁剪时返回 null
     */
    private List<LevelOption> trimOptions(List<LevelOption> rawOptions) {
        // 1. 去重：前端用 optionName 作 key 与选中判断，重名会导致两个选项联动
        Map<String, LevelOption> unique = new LinkedHashMap<>();
        for (LevelOption option : rawOptions) {
            if (option == null || option.getOptionName() == null || option.getOptionName().isBlank()) {
                continue;
            }
            unique.putIfAbsent(option.getOptionName().trim(), option);
        }

        List<LevelOption> trueList = new ArrayList<>();
        List<LevelOption> falseList = new ArrayList<>();
        for (LevelOption option : unique.values()) {
            if (Boolean.TRUE.equals(option.getTrueAnswer())) {
                trueList.add(option);
            } else {
                falseList.add(option);
            }
        }

        if (trueList.size() < MIN_TRUE_OPTIONS || falseList.size() < MIN_FALSE_OPTIONS) {
            return null;
        }

        // 2. 目标总数：不超过上限，也不超过实际可用量
        int targetTotal = Math.min(trueList.size() + falseList.size(), TRIM_MAX_OPTIONS);

        // 3. 目标正确项数：先按目标比例算，再夹到允许区间内
        int trueCount = (int) Math.round(targetTotal * TRIM_TARGET_TRUE_RATIO);
        int minTrue = (int) Math.ceil(targetTotal * TRIM_MIN_TRUE_RATIO);
        int maxTrue = (int) Math.floor(targetTotal * TRIM_MAX_TRUE_RATIO);
        trueCount = Math.max(minTrue, Math.min(maxTrue, trueCount));
        trueCount = Math.min(trueCount, trueList.size());

        int falseCount = Math.min(falseList.size(), targetTotal - trueCount);

        // 4. 干扰项不够时比例会偏高，下调正确项直到比例回到上限以内
        while (trueCount > 1 && (double) trueCount / (trueCount + falseCount) > TRIM_MAX_TRUE_RATIO) {
            trueCount--;
            falseCount = Math.min(falseList.size(), Math.max(falseCount, targetTotal - trueCount));
        }
        // 5. 正确项不够时比例会偏低，砍掉多余干扰项直到比例回到下限以上
        while (falseCount > 0 && (double) trueCount / (trueCount + falseCount) < TRIM_MIN_TRUE_RATIO) {
            falseCount--;
        }

        // 6. 随机抽样而非截取前 N 个：模型输出的选项顺序有固定套路，总取头部会让每次题目高度雷同
        List<LevelOption> picked = new ArrayList<>();
        picked.addAll(pickRandom(trueList, trueCount));
        picked.addAll(pickRandom(falseList, falseCount));

        // 7. 打乱顺序，避免正确项扎堆在列表同一位置
        for (int i = picked.size() - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            LevelOption tmp = picked.get(i);
            picked.set(i, picked.get(j));
            picked.set(j, tmp);
        }

        double ratio = picked.isEmpty() ? 0 : (double) trueCount / picked.size();
        log.info("选项裁剪：原始 {} 个（正确 {} / 干扰 {}）→ 裁剪后 {} 个（正确 {} / 干扰 {}，正确率 {:.0f}%）",
                rawOptions.size(), trueList.size(), falseList.size(),
                picked.size(), trueCount, falseCount, ratio * 100);
        if (picked.size() < TRIM_MIN_OPTIONS) {
            log.warn("裁剪后只剩 {} 个选项，少于目标下限 {} 个（模型给的选项总量不足）",
                    picked.size(), TRIM_MIN_OPTIONS);
        }
        return picked;
    }

    /** 从列表中随机取前 n 个（不修改入参） */
    private List<LevelOption> pickRandom(List<LevelOption> source, int n) {
        List<LevelOption> copy = new ArrayList<>(source);
        for (int i = 0; i < n && i < copy.size(); i++) {
            int j = i + RANDOM.nextInt(copy.size() - i);
            LevelOption tmp = copy.get(i);
            copy.set(i, copy.get(j));
            copy.set(j, tmp);
        }
        return new ArrayList<>(copy.subList(0, Math.min(n, copy.size())));
    }

    /**
     * 判断两个关卡名是否重复或高度相似。
     * 归一化后做包含判断：历史数据里连续 13 次生成的都是同一个名字，只是偶尔带前后缀差异。
     */
    private boolean isSimilar(String a, String b) {
        String na = normalize(a);
        String nb = normalize(b);
        if (na.isEmpty() || nb.isEmpty()) {
            return false;
        }
        return na.equals(nb) || na.contains(nb) || nb.contains(na);
    }

    private String normalize(String name) {
        return name == null ? "" : name.replaceAll("[\\s\\p{Punct}（）【】《》、，。：；！？]", "").toLowerCase();
    }

    /**
     * 取该方向最近生成的关卡名，用于要求模型避免重复。
     */
    private List<String> listRecentLevelNames(String direction) {
        QueryWrapper<Level> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("levelName")
                .eq("direction", direction)
                .orderByDesc("createTime")
                .last("LIMIT " + RECENT_LEVEL_LIMIT);
        return this.list(queryWrapper).stream()
                .map(Level::getLevelName)
                .filter(StrUtil::isNotBlank)
                .toList();
    }

    /**
     * 难度只接受"简单/中等/困难"，模型回传其他值时按薪资本地推算，避免脏值落库
     */
    private String normalizeDifficulty(String difficulty, Integer salary) {
        if ("简单".equals(difficulty) || "中等".equals(difficulty) || "困难".equals(difficulty)) {
            return difficulty;
        }
        return getDifficultyBySalary(salary);
    }

    private String capLength(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    /**
     * 创建降级关卡（当AI服务不可用时使用）
     */
    private Level createFallbackLevel(Integer salary, String direction) {
        Level level = new Level();
        level.setLevelName("系统维护中的临时关卡");
        level.setLevelDesc("抱歉，AI服务暂时不可用，这是一个临时关卡。请稍后再试。");
        level.setOptions("[]"); // 空选项
        level.setDifficulty(getDifficultyBySalary(salary));
        level.setTargetSalary(salary);
        level.setDirection(direction); // 保持用户选择的学习方向
        level.setPriority(LevelPriorityEnum.NORMAL.getValue()); // 默认优先级为普通
        return level;
    }
    
    /**
     * 根据薪资确定难度等级
     */
    private String getDifficultyBySalary(Integer salary) {
        if (salary <= 8000) {
            return "简单";
        } else if (salary <= 15000) {
            return "中等";
        } else {
            return "困难";
        }
    }
}

