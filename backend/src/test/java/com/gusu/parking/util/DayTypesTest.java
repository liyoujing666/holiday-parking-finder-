package com.gusu.parking.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DayTypesTest {

    @Test
    void mapsCalendarLabelsToOccupancyPatternTypes() {
        assertThat(DayTypes.patternType(DayTypes.HOLIDAY)).isEqualTo(1);
        assertThat(DayTypes.patternType(DayTypes.WEEKEND)).isEqualTo(2);
        assertThat(DayTypes.patternType(DayTypes.WORKDAY)).isEqualTo(3);
        // 调休上班日按普通工作日预测，避免把周末样本套用到上班日。
        assertThat(DayTypes.patternType(DayTypes.ADJUSTED_WORKDAY)).isEqualTo(3);
        assertThat(DayTypes.patternType("UNKNOWN")).isEqualTo(3);
        assertThat(DayTypes.patternType(null)).isEqualTo(3);
    }

    @Test
    void onlyStatutoryHolidayAndWeekendAreRestDays() {
        assertThat(DayTypes.isRestDay(DayTypes.HOLIDAY)).isTrue();
        assertThat(DayTypes.isRestDay(DayTypes.WEEKEND)).isTrue();
        assertThat(DayTypes.isRestDay(DayTypes.WORKDAY)).isFalse();
        assertThat(DayTypes.isRestDay(DayTypes.ADJUSTED_WORKDAY)).isFalse();
        assertThat(DayTypes.isRestDay(null)).isFalse();
    }

    @Test
    void labelsAreHumanReadable() {
        assertThat(DayTypes.label(DayTypes.HOLIDAY)).isEqualTo("法定节假日");
        assertThat(DayTypes.label(DayTypes.WEEKEND)).isEqualTo("周末休息日");
        assertThat(DayTypes.label(DayTypes.ADJUSTED_WORKDAY)).isEqualTo("调休上班日");
        assertThat(DayTypes.label(DayTypes.WORKDAY)).isEqualTo("工作日");
        assertThat(DayTypes.label(null)).isEqualTo("未知日期类型");
    }
}
