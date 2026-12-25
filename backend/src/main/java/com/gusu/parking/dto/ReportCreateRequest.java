package com.gusu.parking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReportCreateRequest {
    @NotNull(message = "请选择停车场")
    private Long lotId;

    @NotNull(message = "请填写现场看到的余位")
    @Min(value = 0, message = "余位不能为负数")
    @Max(value = 20000, message = "余位数值超出合理范围")
    private Integer reportedFree;

    @Size(max = 200, message = "补充说明不能超过 200 个字符")
    private String remark;
}
