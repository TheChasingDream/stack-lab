package com.thechasingdream.codertest.model.dto.level;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 提交答案请求体
 */
@Data
public class SubmitAnswerRequest implements Serializable {

    private static final long serialVersionUID = 3191241716373120793L;

    /**
     * 关卡ID
     */
    @NotBlank(message = "关卡ID不能为空")
    private String levelId;

    /**
     * 用户选择的选项
     */
    @NotEmpty(message = "作答选项不能为空")
    private List<String> userOptions;
}

