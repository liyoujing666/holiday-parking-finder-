package com.gusu.parking.controller;

import com.gusu.parking.common.ApiResponse;
import com.gusu.parking.dto.CalendarMonthVO;
import com.gusu.parking.dto.HolidayInfoVO;
import com.gusu.parking.service.CalendarService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/calendar")
public class CalendarController {

    private final CalendarService calendarService;

    public CalendarController(CalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @GetMapping
    public ApiResponse<CalendarMonthVO> month(@RequestParam(required = false) Integer year,
                                               @RequestParam(required = false) Integer month) {
        return ApiResponse.ok(calendarService.getMonth(year, month));
    }

    @GetMapping("/next-holiday")
    public ApiResponse<HolidayInfoVO> nextHoliday(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from) {
        return ApiResponse.ok(calendarService.nextHoliday(from));
    }
}
