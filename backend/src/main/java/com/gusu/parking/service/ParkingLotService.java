package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.dto.ForecastResult;
import com.gusu.parking.dto.HourlyForecastVO;
import com.gusu.parking.dto.LotDetailVO;
import com.gusu.parking.dto.NearbyDestinationVO;
import com.gusu.parking.entity.Destination;
import com.gusu.parking.entity.OccupancyPattern;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.mapper.DestinationMapper;
import com.gusu.parking.mapper.OccupancyPatternMapper;
import com.gusu.parking.mapper.ParkingLotMapper;
import com.gusu.parking.mapper.ParkingReportMapper;
import com.gusu.parking.util.DayTypes;
import com.gusu.parking.util.GeoUtil;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class ParkingLotService {
    private final ParkingLotMapper lotMapper;
    private final DestinationMapper destinationMapper;
    private final OccupancyPatternMapper patternMapper;
    private final ParkingReportMapper reportMapper;
    private final CalendarService calendarService;
    private final ForecastService forecastService;
    private final Clock clock;

    public ParkingLotService(ParkingLotMapper lotMapper, DestinationMapper destinationMapper,
                             OccupancyPatternMapper patternMapper, ParkingReportMapper reportMapper,
                             CalendarService calendarService, ForecastService forecastService, Clock clock) {
        this.lotMapper = lotMapper;
        this.destinationMapper = destinationMapper;
        this.patternMapper = patternMapper;
        this.reportMapper = reportMapper;
        this.calendarService = calendarService;
        this.forecastService = forecastService;
        this.clock = clock;
    }

    public List<ParkingLot> listOpen() {
        return lotMapper.findOpen();
    }

    public ParkingLot requireById(Long id) {
        ParkingLot lot = id == null ? null : lotMapper.findById(id);
        if (lot == null) {
            throw BusinessException.notFound("停车场不存在或已下线");
        }
        return lot;
    }

    public LotDetailVO getDetail(Long id, LocalDate date) {
        ParkingLot lot = requireById(id);
        LocalDate targetDate = date == null ? calendarService.today() : date;
        if (targetDate.isBefore(calendarService.today().minusYears(1)) || targetDate.isAfter(calendarService.today().plusYears(2))) {
            throw BusinessException.badRequest("仅支持查询最近一年至未来两年内的日期");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        var nowInfo = calendarService.resolve(now.toLocalDate());
        var targetInfo = calendarService.resolve(targetDate);
        int nowDayType = DayTypes.patternType(nowInfo.dayType());
        int targetDayType = DayTypes.patternType(targetInfo.dayType());
        Set<Integer> dayTypes = new LinkedHashSet<>();
        dayTypes.add(nowDayType);
        dayTypes.add(targetDayType);
        List<OccupancyPattern> patterns = patternMapper.findByLotAndDayTypes(lot.getId(), new ArrayList<>(dayTypes));

        List<HourlyForecastVO> hours = new ArrayList<>(24);
        for (int hour = 0; hour < 24; hour++) {
            ForecastResult result = forecastService.forecast(lot, now, nowDayType, targetDayType, targetDate, hour, patterns);
            hours.add(new HourlyForecastVO(hour, String.format("%02d:00", hour), result.predictedFreeSpaces(),
                    result.occupancyRate(), result.freeRangeLow(), result.freeRangeHigh(), result.confidence(), result.open()));
        }
        List<NearbyDestinationVO> nearby = nearbyDestinations(lot);
        return new LotDetailVO(lot, targetDate, calendarService.weekdayLabel(targetDate), targetInfo.dayType(),
                targetInfo.dayTypeLabel(), targetInfo.holidayName() == null ? "" : targetInfo.holidayName(),
                targetInfo.description(), hours, nearby, reportMapper.findApprovedByLot(lot.getId(), 3));
    }

    private List<NearbyDestinationVO> nearbyDestinations(ParkingLot lot) {
        List<Destination> destinations = destinationMapper.search(null);
        List<NearbyDestinationVO> result = new ArrayList<>();
        for (Destination destination : destinations) {
            int meters = GeoUtil.estimatedWalkingMeters(lot.getLongitude(), lot.getLatitude(),
                    destination.getLongitude(), destination.getLatitude());
            result.add(new NearbyDestinationVO(destination, meters, GeoUtil.walkingMinutes(meters)));
        }
        result.sort(Comparator.comparingInt(NearbyDestinationVO::distanceMeters));
        return new ArrayList<>(result.subList(0, Math.min(4, result.size())));
    }
}
