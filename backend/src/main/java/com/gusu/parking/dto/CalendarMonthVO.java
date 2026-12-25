package com.gusu.parking.dto;

import java.time.LocalDate;
import java.util.List;

public record CalendarMonthVO(
        int year,
        int month,
        String monthLabel,
        LocalDate today,
        LocalDate previousMonth,
        LocalDate nextMonth,
        List<CalendarDayVO> days
) {
}
