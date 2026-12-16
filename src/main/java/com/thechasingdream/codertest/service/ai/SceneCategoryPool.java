package com.thechasingdream.codertest.service.ai;

import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 关卡场景类别池：讲解与关卡生成共用。
 * <p>
 * <b>为什么讲解侧也需要它</b>：原先只有关卡生成会随机指定场景，讲解只拿到"薪资 + 方向"，
 * 模型自由发挥——而模型对"Java后端开发"的先验就是电商（训练数据里电商案例最多），
 * 实测连续多次讲解都设计电商场景。讲解决定关卡场景后，场景多样性反而比随机指定时更差。
 * <p>
 * <b>多实例共享与并发安全</b>：订单池保存在 Redis 列表中（{@value #QUEUE_KEY}），
 * 通过 Lua 脚本原子完成"首次随机打乱初始化 → 取出队首 → 放回队尾"的轮转。
 * 所有实例共用同一个轮转序列，同一场景在 11 次抽取内不会重复，
 * 也避免了原先进程内 Deque 的 check-then-act 竞态与多实例各自为政的问题。
 */
@Component
public class SceneCategoryPool {

    public static final String QUEUE_KEY = "scene:pool:queue";

    private static final List<String> CATEGORIES = List.of(
            "电商系统（订单、支付、库存、优惠券、退款）",
            "社交平台（用户关系、内容推荐、消息、动态流）",
            "企业管理系统（权限、工作流、审批、组织架构）",
            "数据分析平台（报表、可视化、指标、看板）",
            "物联网应用（设备管理、数据采集、告警）",
            "金融系统（风控、交易、账务、对账）",
            "教育平台（课程、考试、作业、直播）",
            "医疗系统（病历、预约、排队、随访）",
            "内容平台（文章、视频、评论、审核）",
            "物流系统（仓储、配送、路径、签收）",
            "在已有系统的基础上新增功能（给出既有系统与新增功能）"
    );

    /** 队列为空时用 ARGV[1]（按换行分隔的场景列表）初始化，然后取出并放回队尾 */
    private static final DefaultRedisScript<String> PICK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('LLEN', KEYS[1]) == 0 then\n"
                    + "  for item in string.gmatch(ARGV[1], '[^\\n]+') do\n"
                    + "    redis.call('RPUSH', KEYS[1], item)\n"
                    + "  end\n"
                    + "end\n"
                    + "local item = redis.call('LPOP', KEYS[1])\n"
                    + "if not item then return nil end\n"
                    + "redis.call('RPUSH', KEYS[1], item)\n"
                    + "return item",
            String.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 取一个场景类别（所有实例共享同一轮转序列，一轮 11 个场景不重复）。
     *
     * @return 场景类别描述
     */
    public String pick() {
        List<String> shuffled = new ArrayList<>(CATEGORIES);
        Collections.shuffle(shuffled);
        String picked = stringRedisTemplate.execute(
                PICK_SCRIPT, List.of(QUEUE_KEY), String.join("\n", shuffled));
        if (picked != null && !picked.isBlank()) {
            return picked;
        }
        // 脚本异常返回空时的本地兜底
        return CATEGORIES.get(ThreadLocalRandom.current().nextInt(CATEGORIES.size()));
    }

    /** 全部场景类别（仅用于日志与测试） */
    public static List<String> all() {
        return CATEGORIES;
    }
}
