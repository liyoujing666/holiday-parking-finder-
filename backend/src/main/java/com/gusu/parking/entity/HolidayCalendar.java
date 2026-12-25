package com.gusu.parking.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HolidayCalendar {
    private Long id;
    private LocalDate calendarDate;
    private String holidayName;
    /** HOLIDAY / WEEKEND / WORKDAY / ADJUSTED_WORKDAY */
    private String dayType;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
