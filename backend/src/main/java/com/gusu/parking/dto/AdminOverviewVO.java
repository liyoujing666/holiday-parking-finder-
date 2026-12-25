package com.gusu.parking.dto;

import java.util.List;

public record AdminOverviewVO(long destinationCount,
                              long lotCount,
                              long openLotCount,
                              long userCount,
                              long totalSpaces,
                              long totalFreeSpaces,
                              long pendingReportCount,
                              long approvedReportCount,
                              long favoriteCount,
                              List<AdminReportVO> pendingReports,
                              List<HolidayRangeVO> upcomingHolidays) {
}
