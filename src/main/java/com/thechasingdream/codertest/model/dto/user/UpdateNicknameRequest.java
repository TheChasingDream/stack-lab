package com.thechasingdream.codertest.model.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 修改昵称请求体
 */
@Data
public class UpdateNicknameRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 新昵称
     */
    @NotBlank(message = "昵称不能为空")
    @Size(max = 20, message = "昵称不能超过 20 个字符")
    private String nickname;
}
