package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.dto.CalendarDayVO;
import com.gusu.parking.dto.CalendarMonthVO;
import com.gusu.parking.dto.DayInfo;
import com.gusu.parking.dto.HolidayInfoVO;
import com.gusu.parking.entity.HolidayCalendar;
import com.gusu.parking.mapper.HolidayCalendarMapper;
import com.gusu.parking.util.DayTypes;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 日历规则：显式登记的法定节假日与调休上班日优先，其余日期按星期推导为周末或工作日。
 * 管理员可以在后台维护显式登记日，以覆盖下一年度的官方安排。
 */
@Service
public class CalendarService {
    private static final String[] WEEKDAYS = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy年M月");

    private final HolidayCalendarMapper calendarMapper;
    private final Clock clock;

    public CalendarService(HolidayCalendarMapper calendarMapper, Clock clock) {
        this.calendarMapper = calendarMapper;
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public DayInfo resolve(LocalDate date) {
        if (date == null) {
            throw BusinessException.badRequest("请选择要查询的日期");
        }
        return toDayInfo(date, calendarMapper.findByDate(date));
    }

    public CalendarMonthVO getMonth(Integer year, Integer month) {
        LocalDate today = today();
        int targetYear = year == null ? today.getYear() : year;
        int targetMonth = month == null ? today.getMonthValue() : month;
        if (targetYear < 2000 || targetYear > 2100) {
            throw BusinessException.badRequest("年份需在 2000 至 2100 之间");
        }
        if (targetMonth < 1 || targetMonth > 12) {
            throw BusinessException.badRequest("月份需在 1 至 12 之间");
        }
        YearMonth ym = YearMonth.of(targetYear, targetMonth);
        LocalDate first = ym.atDay(1);
        LocalDate last = ym.atEndOfMonth();
        Map<LocalDate, HolidayCalendar> explicit = new HashMap<>();
        for (HolidayCalendar row : calendarMapper.findBetween(first, last)) {
            explicit.put(row.getCalendarDate(), row);
        }
        List<CalendarDayVO> days = new ArrayList<>(ym.lengthOfMonth());
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            LocalDate date = ym.atDay(day);
            DayInfo info = toDayInfo(date, explicit.get(date));
            days.add(new CalendarDayVO(date, day, weekdayLabel(date), info.dayType(), info.dayTypeLabel(),
                    info.holidayName() == null ? "" : info.holidayName(), info.holiday(), info.restDay(), info.description()));
        }
        return new CalendarMonthVO(targetYear, targetMonth, ym.format(MONTH_FORMAT), today,
                first.minusMonths(1), first.plusMonths(1), days);
    }

    public HolidayInfoVO nextHoliday(LocalDate from) {
        LocalDate base = from == null ? today() : from;
        HolidayCalendar next = calendarMapper.findNextHoliday(base);
        LocalDate targetDate;
        if (next != null) {
            targetDate = next.getCalendarDate();
        } else {
            // 未登记的年份回退到工作日历中的下一个休息日：未来 14 天内必有周末（调休上班日会被跳过）。
            targetDate = null;
            for (int offset = 0; offset <= 14; offset++) {
                LocalDate candidate = base.plusDays(offset);
                if (resolve(candidate).restDay()) {
                    targetDate = candidate;
                    break;
                }
            }
            if (targetDate == null) {
                throw BusinessException.notFound("暂未找到可用的休息日，请检查日历配置");
            }
        }
        DayInfo info = resolve(targetDate);
        return new HolidayInfoVO(targetDate, weekdayLabel(targetDate), info.dayType(), info.dayTypeLabel(),
                info.holidayName() == null ? "" : info.holidayName(), info.holiday(), info.restDay(),
                info.description(), ChronoUnit.DAYS.between(base, targetDate));
    }

    public String weekdayLabel(LocalDate date) {
        return WEEKDAYS[date.getDayOfWeek().getValue() - 1];
    }

    private DayInfo toDayInfo(LocalDate date, HolidayCalendar row) {
        if (row != null) {
            return new DayInfo(date, row.getDayType(), row.getHolidayName(), row.getDescription());
        }
        boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
        if (weekend) {
            return new DayInfo(date, DayTypes.WEEKEND, "", "常规周末休息日");
        }
        return new DayInfo(date, DayTypes.WORKDAY, "", "常规工作日");
    }
}
