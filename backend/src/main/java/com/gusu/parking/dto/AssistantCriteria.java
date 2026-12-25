package com.gusu.parking.dto;

import com.gusu.parking.entity.Destination;
import lombok.Data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 自然语言需求经规则解析后的结构化条件，每个推断值都带“是否默认假设”标记。 */
@Data
public class AssistantCriteria {
    private String originalText;
    private Destination destination;
    private String destinationKeyword;
    private LocalDate date;
    private String dateLabel;
    private boolean dateAssumed;
    private Integer hour;
    private String hourLabel;
    private boolean hourAssumed;
    private Integer durationHours;
    private boolean durationAssumed;
    private String preference;
    private String preferenceLabel;
    private Integer maxWalkMeters;
    private boolean requireCharging;
    private boolean requireAccessible;
    private List<String> recognizedNeeds = new ArrayList<>();
    private List<String> unsupportedNeeds = new ArrayList<>();
    private List<String> assumptions = new ArrayList<>();
    private String interpretation;
}
