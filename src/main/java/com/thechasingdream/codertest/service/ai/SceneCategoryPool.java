package com.thechasingdream.codertest.service.ai;

import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 关卡场景类别池：讲解与关卡生成共用。
 * <p>
 * <b>为什么讲解侧也需要它</b>：原先只有关卡生成会随机指定场景，讲解只拿到"薪资 + 方向"，
 * 模型自由发挥——而模型对"Java后端开发"的先验就是电商（训练数据里电商案例最多），
 * 实测连续多次讲解都设计电商场景。讲解决定关卡场景后，场景多样性反而比随机指定时更差。
 * <p>
 * <b>为什么要有近期去重</b>：纯随机抽取在 11 类场景下仍有不低的连续重复概率
 * （同一场景连续出现两次约 9%）。这里记住最近用过的几类，抽取时排除，
 * 保证连续 {@link #AVOID_RECENT} 次内不重复。
 * <p>
 * 进程级共享，不落库：场景只用于当次生成的提示词约束，不属于关卡数据。
 */
public final class SceneCategoryPool {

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

    /** 抽取时排除最近用过的这么多个场景 */
    private static final int AVOID_RECENT = 5;

    /** 最近用过的场景（进程级共享，跨用户也去重：目的是避免连续重复，不要求按用户隔离） */
    private static final Deque<String> RECENT = new ConcurrentLinkedDeque<>();

    private SceneCategoryPool() {
    }

    /**
     * 随机取一个场景类别，排除最近用过的。
     *
     * @return 场景类别描述
     */
    public static String pick() {
        List<String> candidates = CATEGORIES.stream()
                .filter(category -> !RECENT.contains(category))
                .toList();
        // 候选为空只可能是 AVOID_RECENT >= CATEGORIES.size()，当前配置下不会发生；兜底取全集
        List<String> pool = candidates.isEmpty() ? CATEGORIES : candidates;
        String scene = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));

        RECENT.addLast(scene);
        while (RECENT.size() > AVOID_RECENT) {
            RECENT.pollFirst();
        }
        return scene;
    }

    /** 全部场景类别（仅用于日志与测试） */
    public static List<String> all() {
        return CATEGORIES;
    }
}
