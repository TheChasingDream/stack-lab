package com.thechasingdream.codertest.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.thechasingdream.codertest.model.entity.Level;

/**
 * 关卡服务
 */
public interface LevelService extends IService<Level> {

    /**
     * 根据用户薪资和学习方向生成关卡
     *
     * @param salary 用户当前薪资
     * @param direction 学习方向（可选，为空时默认为全栈开发）
     * @return 生成的关卡
     */
    Level generateLevel(Integer salary, String direction);

    /**
     * 根据用户薪资、学习方向和已展示的讲解生成关卡
     *
     * @param salary 用户当前薪资
     * @param direction 学习方向（可选，为空时默认为全栈开发）
     * @param explanation 用户已看过的 AI 讲解全文（可选）。
     *                    非空时关卡必须与讲解里承诺的场景一致，不再随机指定场景类别；
     *                    为空时按场景池随机指定（用户没看讲解直接生成，不存在"预告对不上"）
     * @return 生成的关卡
     */
    Level generateLevel(Integer salary, String direction, String explanation);
}

