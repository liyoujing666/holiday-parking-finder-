package com.gusu.parking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AssistantRequest {
    @NotBlank(message = "请输入你的停车需求")
    @Size(max = 200, message = "描述请控制在 200 个字符以内")
    private String message;
}
