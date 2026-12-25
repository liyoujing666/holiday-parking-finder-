package com.gusu.parking.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminLotRequest {
    @NotBlank(message = "请填写停车场编号")
    @Pattern(regexp = "^[A-Za-z0-9_-]{2,30}$", message = "停车场编号需为 2-30 位字母、数字、下划线或短横线")
    private String code;

    @NotBlank(message = "请填写停车场名称")
    @Size(max = 80, message = "停车场名称不能超过 80 个字符")
    private String name;

    @NotBlank(message = "请填写所在区县")
    @Size(max = 32, message = "区县名称不能超过 32 个字符")
    private String district;

    @NotBlank(message = "请填写详细地址")
    @Size(max = 160, message = "地址不能超过 160 个字符")
    private String address;

    @NotNull(message = "请填写经度")
    @DecimalMin(value = "73.0", message = "经度超出中国境内合理范围")
    @DecimalMax(value = "136.0", message = "经度超出中国境内合理范围")
    private BigDecimal longitude;

    @NotNull(message = "请填写纬度")
    @DecimalMin(value = "3.0", message = "纬度超出中国境内合理范围")
    @DecimalMax(value = "54.0", message = "纬度超出中国境内合理范围")
    private BigDecimal latitude;

    @NotNull(message = "请填写总泊位数")
    @Min(value = 1, message = "总泊位数至少为 1")
    @Max(value = 20000, message = "总泊位数不能超过 20000")
    private Integer totalSpaces;

    @Min(value = 0, message = "当前余位不能为负数")
    @Max(value = 20000, message = "当前余位不能超过 20000")
    private Integer freeSpaces;

    @NotNull(message = "请填写每小时价格")
    @DecimalMin(value = "0.0", message = "每小时价格不能为负数")
    @DecimalMax(value = "999.99", message = "每小时价格不能超过 999.99 元")
    private BigDecimal pricePerHour;

    @NotNull(message = "请填写日封顶价（0 表示不封顶）")
    @DecimalMin(value = "0.0", message = "日封顶价不能为负数")
    @DecimalMax(value = "999.99", message = "日封顶价不能超过 999.99 元")
    private BigDecimal dailyCap;

    @NotBlank(message = "请填写开放时段，例如 07:00-22:00")
    private String openHours;

    private Boolean hasCharging;
    private Boolean hasAccessible;
    private Boolean hasGuard;

    @Size(max = 80, message = "运营管理方不能超过 80 个字符")
    private String operator;

    @Size(max = 120, message = "数据来源说明不能超过 120 个字符")
    private String dataSource;

    @Size(max = 240, message = "服务提示不能超过 240 个字符")
    private String notice;

    @Pattern(regexp = "^(OPEN|MAINTENANCE|CLOSED)$", message = "运营状态只能是 OPEN、MAINTENANCE 或 CLOSED")
    private String status;
}
