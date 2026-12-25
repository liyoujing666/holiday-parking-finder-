package com.gusu.parking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class HolidayUpsertRequest {
    @NotNull(message = "请选择日期")
    private LocalDate date;

    @NotBlank(message = "请选择日期类型")
    @Pattern(regexp = "^(HOLIDAY|WEEKEND|WORKDAY|ADJUSTED_WORKDAY)$", message = "日期类型不合法")
    private String dayType;

    @Size(max = 40, message = "节日名称不能超过 40 个字符")
    private String holidayName;

    @Size(max = 100, message = "调休说明不能超过 100 个字符")
    private String description;
}
