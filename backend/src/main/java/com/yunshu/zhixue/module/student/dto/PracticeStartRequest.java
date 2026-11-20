package com.yunshu.zhixue.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PracticeStartRequest {

    /** 客户端会话键；用于交卷幂等。 */
    private String clientSessionKey;

    /** 顺序/随机练习必填。 */
    private Long stageId;

    /** 错题重练可选；用于优先学科。 */
    private Long subjectId;

    @NotBlank(message = "请选择练习模式")
    private String mode;

    private Long dimensionId;

    /** 单题重练必填。 */
    private Long questionId;
}
