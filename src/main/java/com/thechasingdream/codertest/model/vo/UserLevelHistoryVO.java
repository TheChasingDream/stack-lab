package com.thechasingdream.codertest.model.vo;

import com.thechasingdream.codertest.model.entity.UserLevel;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 闯关历史列表项（精简字段）：列表页不需要完整报告的大文本字段。
 */
@Data
public class UserLevelHistoryVO implements Serializable {

    private Long id;

    private Long levelId;

    /** 关卡名称，列表查询时按 levelId 回填 */
    private String levelName;

    private Integer score;

    private Integer salaryChange;

    private String comment;

    private LocalDateTime createTime;

    public static UserLevelHistoryVO from(UserLevel userLevel) {
        if (userLevel == null) {
            return null;
        }
        UserLevelHistoryVO vo = new UserLevelHistoryVO();
        vo.setId(userLevel.getId());
        vo.setLevelId(userLevel.getLevelId());
        vo.setScore(userLevel.getScore());
        vo.setSalaryChange(userLevel.getSalaryChange());
        vo.setComment(userLevel.getComment());
        vo.setCreateTime(userLevel.getCreateTime());
        return vo;
    }
}
