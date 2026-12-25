package com.gusu.parking.dto;

import com.gusu.parking.util.DayTypes;

import java.time.LocalDate;

public record DayInfo(
        LocalDate date,
        String dayType,
        String holidayName,
        String description
) {
    public String dayTypeLabel() {
        return DayTypes.label(dayType);
    }

    public boolean holiday() {
        return DayTypes.HOLIDAY.equals(dayType);
    }

    public boolean restDay() {
        return DayTypes.isRestDay(dayType);
    }
}
