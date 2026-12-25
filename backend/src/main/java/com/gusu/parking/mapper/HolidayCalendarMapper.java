package com.gusu.parking.mapper;

import com.gusu.parking.dto.HolidayRangeVO;
import com.gusu.parking.entity.HolidayCalendar;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

public interface HolidayCalendarMapper {
    HolidayCalendar findByDate(@Param("date") LocalDate date);

    List<HolidayCalendar> findBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);

    HolidayCalendar findNextHoliday(@Param("from") LocalDate from);

    int upsert(HolidayCalendar row);

    int deleteBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);

    List<HolidayRangeVO> findUpcomingRanges(@Param("today") LocalDate today, @Param("limit") int limit);
}
