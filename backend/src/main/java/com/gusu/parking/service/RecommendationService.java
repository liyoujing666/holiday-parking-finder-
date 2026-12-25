package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.dto.ForecastResult;
import com.gusu.parking.dto.RecommendationItemVO;
import com.gusu.parking.dto.RecommendationRequest;
import com.gusu.parking.dto.RecommendationResponse;
import com.gusu.parking.entity.Destination;
import com.gusu.parking.entity.OccupancyPattern;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.mapper.OccupancyPatternMapper;
import com.gusu.parking.mapper.ParkingLotMapper;
import com.gusu.parking.util.DayTypes;
import com.gusu.parking.util.GeoUtil;
import com.gusu.parking.util.OpeningHours;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 可解释的多因子推荐：先按硬条件过滤，再按偏好权重对距离、预计空位、价格三个 0~100 分项加权。
 * 所有权重和分项都随响应返回，前端可以展示“为什么推荐它”。
 */
@Service
public class RecommendationService {
    private static final double MAX_PRICE_SCORE_REFERENCE = 30.0d;

    private final ParkingLotMapper lotMapper;
    private final OccupancyPatternMapper patternMapper;
    private final DestinationService destinationService;
    private final CalendarService calendarService;
    private final ForecastService forecastService;
    private final Clock clock;

    public RecommendationService(ParkingLotMapper lotMapper, OccupancyPatternMapper patternMapper,
                                 DestinationService destinationService, CalendarService calendarService,
                                 ForecastService forecastService, Clock clock) {
        this.lotMapper = lotMapper;
        this.patternMapper = patternMapper;
        this.destinationService = destinationService;
        this.calendarService = calendarService;
        this.forecastService = forecastService;
        this.clock = clock;
    }

    public RecommendationResponse recommend(RecommendationRequest request) {
        Destination destination = destinationService.requireById(request.getDestinationId());
        Preference preference = Preference.from(request.getPreference());
        int durationHours = request.getDurationHours() == null ? 4 : request.getDurationHours();
        int maxWalk = request.getMaxWalkMeters() == null ? 3000 : request.getMaxWalkMeters();
        boolean requireCharging = Boolean.TRUE.equals(request.getRequireCharging());
        boolean requireAccessible = Boolean.TRUE.equals(request.getRequireAccessible());
        int minFree = request.getMinFreeSpaces() == null ? 0 : request.getMinFreeSpaces();
        int limit = request.getLimit() == null ? 5 : request.getLimit();
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalDate date = request.getDate() == null ? today : request.getDate();
        if (date.isBefore(today)) {
            throw BusinessException.badRequest("不能查询已经过去的日期");
        }
        if (date.isAfter(today.plusYears(2))) {
            throw BusinessException.badRequest("仅支持查询未来两年内的出行安排");
        }
        int hour = request.getHour() == null ? now.getHour() : request.getHour();
        if (date.equals(today) && hour < now.getHour()) {
            throw BusinessException.badRequest("不能查询今天已经过去的时段，请选择当前或更晚的时间");
        }

        var nowInfo = calendarService.resolve(today);
        var targetInfo = calendarService.resolve(date);
        int nowDayType = DayTypes.patternType(nowInfo.dayType());
        int targetDayType = DayTypes.patternType(targetInfo.dayType());
        Set<Integer> dayTypes = new LinkedHashSet<>();
        dayTypes.add(nowDayType);
        dayTypes.add(targetDayType);

        List<ParkingLot> openLots = lotMapper.findOpen();
        List<ParkingLot> eligible = new ArrayList<>();
        Map<Long, Integer> distanceByLot = new HashMap<>();
        for (ParkingLot lot : openLots) {
            int meters = GeoUtil.estimatedWalkingMeters(destination.getLongitude(), destination.getLatitude(),
                    lot.getLongitude(), lot.getLatitude());
            if (meters > maxWalk) {
                continue;
            }
            if (requireCharging && !Boolean.TRUE.equals(lot.getHasCharging())) {
                continue;
            }
            if (requireAccessible && !Boolean.TRUE.equals(lot.getHasAccessible())) {
                continue;
            }
            if (!OpeningHours.isOpenAtHour(lot.getOpenHours(), hour)) {
                continue;
            }
            eligible.add(lot);
            distanceByLot.put(lot.getId(), meters);
        }

        Map<Long, List<OccupancyPattern>> patternsByLot = new HashMap<>();
        if (!eligible.isEmpty()) {
            List<Long> ids = eligible.stream().map(ParkingLot::getId).toList();
            List<OccupancyPattern> patterns = patternMapper.findByLotIdsAndDayTypes(ids, new ArrayList<>(dayTypes));
            if (patterns != null) {
                patternsByLot = patterns.stream().collect(Collectors.groupingBy(OccupancyPattern::getLotId));
            }
        }

        List<RecommendationItemVO> ranked = new ArrayList<>();
        for (ParkingLot lot : eligible) {
            int meters = distanceByLot.get(lot.getId());
            ForecastResult forecast = forecastService.forecast(lot, now, nowDayType, targetDayType, date, hour,
                    patternsByLot.getOrDefault(lot.getId(), List.of()));
            if (forecast.predictedFreeSpaces() < minFree) {
                continue;
            }
            Price price = estimatePrice(lot, durationHours);
            double distanceScore = round1(100.0d * clamp(1.0d - (double) meters / maxWalk, 0.0d, 1.0d));
            double availabilityScore = round1(100.0d * (1.0d - forecast.occupancyRate()));
            double priceScore = round1(100.0d * clamp(1.0d - price.amount().doubleValue() / MAX_PRICE_SCORE_REFERENCE, 0.0d, 1.0d));
            double matchScore = round1(preference.distanceWeight * distanceScore
                    + preference.availabilityWeight * availabilityScore
                    + preference.priceWeight * priceScore);
            int walkingMinutes = GeoUtil.walkingMinutes(meters);
            List<String> reasons = new ArrayList<>();
            reasons.add(String.format("距%s约 %d 米，步行约 %d 分钟（估算）", destination.getName(), meters, walkingMinutes));
            reasons.add(String.format("预计 %02d:00 有 %d 个空位，置信度 %d%%", hour,
                    forecast.predictedFreeSpaces(), Math.round(forecast.confidence() * 100)));
            reasons.add(price.capApplied()
                    ? "预计停车费 ¥" + price.amount().toPlainString() + "（已按日封顶计）"
                    : "预计停车费 ¥" + price.amount().toPlainString() + "（" + durationHours + " 小时）");
            if (Boolean.TRUE.equals(lot.getHasCharging())) {
                reasons.add("配备充电桩");
            }
            if (Boolean.TRUE.equals(lot.getHasAccessible())) {
                reasons.add("有无障碍车位");
            }
            ranked.add(new RecommendationItemVO(lot, meters, walkingMinutes, price.amount(), price.capApplied(), forecast,
                    distanceScore, availabilityScore, priceScore, matchScore, reasons));
        }
        ranked.sort(Comparator.comparingDouble(RecommendationItemVO::matchScore).reversed()
                .thenComparingInt(RecommendationItemVO::distanceMeters)
                .thenComparing(item -> item.lot().getId()));
        List<RecommendationItemVO> top = new ArrayList<>(ranked.subList(0, Math.min(limit, ranked.size())));

        String summary;
        if (ranked.isEmpty()) {
            summary = "当前条件下暂无匹配停车场，请尝试放宽步行距离或取消部分筛选条件。";
        } else {
            RecommendationItemVO first = ranked.get(0);
            summary = String.format("共 %d 个停车场符合条件，综合推荐「%s」（匹配度 %.1f 分）",
                    ranked.size(), first.lot().getName(), first.matchScore());
        }
        return new RecommendationResponse(destination, date, calendarService.weekdayLabel(date), targetInfo.dayType(),
                targetInfo.dayTypeLabel(), targetInfo.holidayName() == null ? "" : targetInfo.holidayName(),
                targetInfo.description(), hour, String.format("%02d:00", hour), durationHours, now,
                preference.name(), preference.label, preference.description, maxWalk, requireCharging, requireAccessible,
                minFree, BigDecimal.valueOf(preference.priceWeight), BigDecimal.valueOf(preference.availabilityWeight),
                BigDecimal.valueOf(preference.distanceWeight), openLots.size(), ranked.size(), top, summary);
    }

    private Price estimatePrice(ParkingLot lot, int durationHours) {
        BigDecimal hourly = lot.getPricePerHour() == null ? BigDecimal.ZERO : lot.getPricePerHour();
        BigDecimal raw = hourly.multiply(BigDecimal.valueOf(durationHours));
        BigDecimal cap = lot.getDailyCap();
        boolean capApplied = cap != null && cap.compareTo(BigDecimal.ZERO) > 0 && raw.compareTo(cap) > 0;
        BigDecimal amount = (capApplied ? cap : raw).setScale(2, RoundingMode.HALF_UP);
        return new Price(amount, capApplied);
    }

    private double clamp(double value, double low, double high) {
        return Math.max(low, Math.min(high, value));
    }

    private double round1(double value) {
        return Math.round(value * 10.0d) / 10.0d;
    }

    private record Price(BigDecimal amount, boolean capApplied) {
    }

    public enum Preference {
        BALANCED("均衡推荐", "距离 45% · 空位 30% · 价格 25%", 0.45d, 0.30d, 0.25d),
        DISTANCE("少走路优先", "距离 60% · 空位 20% · 价格 20%", 0.60d, 0.20d, 0.20d),
        AVAILABILITY("空位充足优先", "空位 55% · 距离 25% · 价格 20%", 0.25d, 0.55d, 0.20d),
        PRICE("价格实惠优先", "价格 55% · 距离 25% · 空位 20%", 0.25d, 0.20d, 0.55d);

        public final String label;
        public final String description;
        public final double distanceWeight;
        public final double availabilityWeight;
        public final double priceWeight;

        Preference(String label, String description, double distanceWeight, double availabilityWeight, double priceWeight) {
            this.label = label;
            this.description = description;
            this.distanceWeight = distanceWeight;
            this.availabilityWeight = availabilityWeight;
            this.priceWeight = priceWeight;
        }

        public static Preference from(String raw) {
            if (raw == null || raw.isBlank()) {
                return BALANCED;
            }
            try {
                return Preference.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw BusinessException.badRequest("不支持的推荐偏好，请选择 BALANCED、DISTANCE、AVAILABILITY 或 PRICE");
            }
        }
    }
}
