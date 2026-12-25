package com.gusu.parking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReportReviewRequest {
    @NotBlank(message = "请选择审核结果")
    @Pattern(regexp = "^(APPROVED|REJECTED)$", message = "审核结果只能是 APPROVED 或 REJECTED")
    private String status;

    @Size(max = 200, message = "审核说明不能超过 200 个字符")
    private String reviewNote;
}
