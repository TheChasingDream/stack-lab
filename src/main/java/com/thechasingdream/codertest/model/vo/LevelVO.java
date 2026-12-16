package com.thechasingdream.codertest.model.vo;

import cn.hutool.json.JSONUtil;
import com.thechasingdream.codertest.model.dto.ai.LevelOption;
import com.thechasingdream.codertest.model.entity.Level;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 关卡视图对象（面向答题者）：选项只保留 optionName，不携带 trueAnswer，
 * 避免正确答案随着关卡接口下发给客户端。
 */
@Data
@Slf4j
public class LevelVO implements Serializable {

    private Long id;

    private String levelName;

    private String levelDesc;

    /** JSON 字符串，元素仅含 optionName */
    private String options;

    private String difficulty;

    private Integer targetSalary;

    private String direction;

    private Integer priority;

    private LocalDateTime createTime;

    @Data
    public static class OptionVO implements Serializable {

        private String optionName;

        public OptionVO() {
        }

        public OptionVO(String optionName) {
            this.optionName = optionName;
        }
    }

    public static LevelVO from(Level level) {
        if (level == null) {
            return null;
        }
        LevelVO vo = new LevelVO();
        vo.setId(level.getId());
        vo.setLevelName(level.getLevelName());
        vo.setLevelDesc(level.getLevelDesc());
        vo.setDifficulty(level.getDifficulty());
        vo.setTargetSalary(level.getTargetSalary());
        vo.setDirection(level.getDirection());
        vo.setPriority(level.getPriority());
        vo.setCreateTime(level.getCreateTime());
        vo.setOptions(stripAnswers(level.getOptions()));
        return vo;
    }

    private static String stripAnswers(String optionsJson) {
        try {
            List<LevelOption> options = JSONUtil.toList(optionsJson, LevelOption.class);
            List<OptionVO> safeOptions = options.stream()
                    .filter(option -> option != null && option.getOptionName() != null)
                    .map(option -> new OptionVO(option.getOptionName()))
                    .toList();
            return JSONUtil.toJsonStr(safeOptions);
        } catch (Exception e) {
            log.warn("解析关卡选项失败，返回空选项：{}", e.getMessage());
            return "[]";
        }
    }
}
