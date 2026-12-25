package com.gusu.parking.service;

import com.gusu.parking.dto.ForecastResult;
import com.gusu.parking.entity.OccupancyPattern;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.util.DayTypes;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ForecastServiceTest {
    private final ForecastService service = new ForecastService();

    private ParkingLot lot(int total, int free, String openHours) {
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setTotalSpaces(total);
        lot.setFreeSpaces(free);
        lot.setOpenHours(openHours);
        return lot;
    }

    private OccupancyPattern pattern(int dayType, int hour, double rate, int sampleDays) {
        OccupancyPattern p = new OccupancyPattern();
        p.setLotId(1L);
        p.setDayType(dayType);
        p.setHourSlot(hour);
        p.setOccupancyRate(BigDecimal.valueOf(rate));
        p.setSampleDays(sampleDays);
        return p;
    }

    @Test
    void currentHourShowsRealTimeVacancyInsteadOfPrediction() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 10, 15);
        ParkingLot lot = lot(100, 30, "00:00-24:00");
        List<OccupancyPattern> patterns = List.of(pattern(2, 10, 0.9, 20));

        ForecastResult result = service.forecast(lot, now, DayTypes.patternType("WEEKEND"), DayTypes.patternType("WEEKEND"),
                now.toLocalDate(), 10, patterns);

        assertThat(result.predictedFreeSpaces()).isEqualTo(30);
        assertThat(result.freeRangeLow()).isEqualTo(30);
        assertThat(result.freeRangeHigh()).isEqualTo(30);
        assertThat(result.confidence()).isEqualTo(1.0);
        assertThat(result.open()).isTrue();
        assertThat(result.sampleDays()).isEqualTo(20);
    }

    @Test
    void futurePredictionUsesTargetPatternAndClampsResidualToFifteenPoints() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 10, 15);
        ParkingLot lot = lot(100, 30, "00:00-24:00");
        double currentBase = service.defaultRate(3, 10);
        double actualRate = 0.70;
        double residual = Math.max(-0.15, Math.min(0.15, (actualRate - currentBase) * 0.5));
        double target = 0.80;
        double predictedRate = Math.min(0.98, target + residual);
        int expectedFree = (int) Math.round(100 * (1 - predictedRate));

        ForecastResult result = service.forecast(lot, now, 3, 1, LocalDate.of(2026, 12, 22), 14,
                List.of(pattern(1, 14, target, 12)));

        assertThat(result.predictedFreeSpaces()).isEqualTo(expectedFree);
        assertThat(result.occupancyRate()).isBetween(0.80, 0.96);
        assertThat(result.freeRangeLow()).isLessThanOrEqualTo(result.predictedFreeSpaces());
        assertThat(result.freeRangeHigh()).isGreaterThanOrEqualTo(result.predictedFreeSpaces());
        assertThat(result.freeRangeLow()).isGreaterThanOrEqualTo(0);
        assertThat(result.freeRangeHigh()).isLessThanOrEqualTo(100);
        // 0.66 + 0.16*12/30 + 0.08*(1-2/14) = 0.79257… → 0.79
        assertThat(result.confidence()).isBetween(0.78, 0.80);
        assertThat(result.sampleDays()).isEqualTo(12);
    }

    @Test
    void coldStartUsesBuiltInCurveAndCapsConfidenceAt068() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 14, 9, 0);
        ParkingLot lot = lot(200, 120, "07:00-22:00");
        double currentBase = service.defaultRate(3, 9);
        double actualRate = 0.40;
        double residual = Math.max(-0.15, Math.min(0.15, (actualRate - currentBase) * 0.5));
        double predictedRate = Math.max(0.03, Math.min(0.98, service.defaultRate(1, 13) + residual));
        int expected = (int) Math.round(200 * (1 - predictedRate));

        ForecastResult result = service.forecast(lot, now, 3, 1, now.toLocalDate().plusDays(1), 13, List.of());

        assertThat(result.predictedFreeSpaces()).isEqualTo(expected);
        assertThat(result.confidence()).isLessThanOrEqualTo(0.68);
        assertThat(result.confidence()).isGreaterThanOrEqualTo(0.66);
        assertThat(result.sampleDays()).isZero();
        assertThat(result.open()).isTrue();
    }

    @Test
    void openingHoursOnlyMarkAvailabilityAndDoNotFakeOpenSlot() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 10, 0);
        ForecastResult closed = service.forecast(lot(80, 40, "08:00-18:00"), now, 2, 2, now.toLocalDate(), 20, List.of());
        ForecastResult open = service.forecast(lot(80, 40, "08:00-18:00"), now, 2, 2, now.toLocalDate(), 17, List.of());

        assertThat(closed.open()).isFalse();
        assertThat(closed.predictedFreeSpaces()).isBetween(0, 80);
        assertThat(open.open()).isTrue();
        assertThat(closed.confidence()).isLessThanOrEqualTo(0.68);
    }

    @Test
    void defaultCurvesStayInSafeBoundsForEveryDayTypeAndHour() {
        for (int dayType : new int[]{1, 2, 3}) {
            for (int hour = 0; hour < 24; hour++) {
                double rate = service.defaultRate(dayType, hour);
                assertThat(rate).as("dayType %s hour %s", dayType, hour).isBetween(0.05, 0.95);
            }
        }
        assertThat(service.defaultRate(1, 13)).isGreaterThan(service.defaultRate(1, 3));
        assertThat(service.defaultRate(2, 13)).isGreaterThan(service.defaultRate(2, 3));
        assertThat(service.defaultRate(3, 12)).isGreaterThan(service.defaultRate(3, 3));
    }

    @Test
    void oddVacancyInputsAreNormalizedSoForecastNeverLeavesLotCapacity() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 20, 10, 0);
        ForecastResult overCapacity = service.forecast(lot(50, 999, "00:00-24:00"), now, 2, 1, now.toLocalDate(), 13, List.of());
        ForecastResult negative = service.forecast(lot(50, -8, "00:00-24:00"), now, 2, 1, now.toLocalDate(), 13, List.of());

        for (ForecastResult r : List.of(overCapacity, negative)) {
            assertThat(r.predictedFreeSpaces()).isBetween(0, 50);
            assertThat(r.freeRangeLow()).isBetween(0, 50);
            assertThat(r.freeRangeHigh()).isBetween(0, 50);
        }
    }
}
