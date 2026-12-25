package com.gusu.parking.dto;

import java.time.LocalDate;

public record CalendarDayVO(
        LocalDate date,
        int dayOfMonth,
        String weekdayLabel,
        String dayType,
        String dayTypeLabel,
        String holidayName,
        boolean holiday,
        boolean restDay,
        String description
) {
}
