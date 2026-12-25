package com.gusu.parking.dto;

import com.gusu.parking.entity.ParkingLot;

import java.time.LocalDate;
import java.util.List;

public record LotDetailVO(
        ParkingLot lot,
        LocalDate date,
        String weekdayLabel,
        String dayType,
        String dayTypeLabel,
        String holidayName,
        String description,
        List<HourlyForecastVO> hourlyForecasts,
        List<NearbyDestinationVO> nearbyDestinations,
        List<PublicReportVO> recentReports
) {
}
