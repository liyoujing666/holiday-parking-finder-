package com.gusu.parking.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** 回归：曾因正则捕获组编号错误，把开始小时当成结束小时解析，导致详情接口 500。 */
class OpeningHoursTest {

    @ParameterizedTest
    @ValueSource(strings = {"07:00-22:00", "00:00-24:00", "09:30-10:00", "23:59-24:00", "00:00-00:01"})
    void acceptsSameDayRangesWithNonCapturingGroups(String text) {
        assertThat(OpeningHours.isWellFormed(text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"7:00-22:00", "07:60-22:00", "24:00-24:00", "22:00-07:00", "08:00-08:00",
            "07:00-25:00", "07:00-24:01", "not-a-range", "07:00-22:00 ", "07-22", "07:00~22:00"})
    void rejectsMalformedOrOvernightRanges(String text) {
        assertThat(OpeningHours.isWellFormed(text)).isFalse();
    }

    @Test
    void rejectsNullAndEmpty() {
        assertThat(OpeningHours.isWellFormed(null)).isFalse();
        assertThat(OpeningHours.isWellFormed("")).isFalse();
        assertThat(OpeningHours.isOpenAtHour(null, 10)).isFalse();
        assertThat(OpeningHours.isOpenAtHour("bad", 10)).isFalse();
    }

    @Test
    void openingHourIsIncludedAndClosingHourIsExcluded() {
        assertThat(OpeningHours.isOpenAtHour("07:00-22:00", 6)).isFalse();
        assertThat(OpeningHours.isOpenAtHour("07:00-22:00", 7)).isTrue();
        assertThat(OpeningHours.isOpenAtHour("07:00-22:00", 21)).isTrue();
        assertThat(OpeningHours.isOpenAtHour("07:00-22:00", 22)).isFalse();
        assertThat(OpeningHours.isOpenAtHour("07:00-22:00", 23)).isFalse();
    }

    @Test
    void fullDayRangeCoversEveryHour() {
        for (int hour = 0; hour < 24; hour++) {
            assertThat(OpeningHours.isOpenAtHour("00:00-24:00", hour)).as("hour %s", hour).isTrue();
        }
        assertThat(OpeningHours.isOpenAtHour("00:00-24:00", 24)).isFalse();
        assertThat(OpeningHours.isOpenAtHour("00:00-24:00", -1)).isFalse();
    }

    @Test
    void openAtTimeRespectsMinutePrecision() {
        assertThat(OpeningHours.isOpenAtTime("08:00-18:00", LocalTime.of(7, 59, 59))).isFalse();
        assertThat(OpeningHours.isOpenAtTime("08:00-18:00", LocalTime.of(8, 0))).isTrue();
        assertThat(OpeningHours.isOpenAtTime("08:00-18:00", LocalTime.of(17, 59, 59))).isTrue();
        assertThat(OpeningHours.isOpenAtTime("08:00-18:00", LocalTime.of(18, 0))).isFalse();
        assertThat(OpeningHours.isOpenAtTime("00:00-24:00", LocalTime.of(23, 59, 59))).isTrue();
        assertThat(OpeningHours.isOpenAtTime("08:00-18:00", null)).isFalse();
        assertThat(OpeningHours.isOpenAtTime("bad", LocalTime.NOON)).isFalse();
    }
}
