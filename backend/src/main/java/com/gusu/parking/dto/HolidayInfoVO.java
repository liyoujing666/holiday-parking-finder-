package com.gusu.parking.dto;

import java.time.LocalDate;

public record HolidayInfoVO(
        LocalDate date,
        String weekdayLabel,
        String dayType,
        String dayTypeLabel,
        String holidayName,
        boolean holiday,
        boolean restDay,
        String description,
        long daysUntil
) {
}
