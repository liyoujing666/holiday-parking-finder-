package com.gusu.parking.service;

import com.gusu.parking.dto.ForecastResult;
import com.gusu.parking.entity.OccupancyPattern;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.util.DayTypes;
import com.gusu.parking.util.OpeningHours;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 空位预测：以该停车场同日类型、同时段的历史平均占用率为基线，
 * 用“实时占用率 − 当前时段历史基线”的偏差做保守修正（50%，并限制在 ±15 个百分点）。
 *
 * 这是可解释的基线 + 实时残差模型，不是机器学习模型；节日当天的样本会在历史样本中体现，
 * 冷启动或新登记停车场缺少样本时回退到内置的一般节假日/周末/工作日曲线。
 */
@Service
public class ForecastService {
    private static final double RESIDUAL_WEIGHT = 0.50d;
    private static final double MAX_RESIDUAL = 0.15d;
    private static final double MIN_RATE = 0.03d;
    private static final double MAX_RATE = 0.98d;

    public ForecastResult forecast(ParkingLot lot,
                                   LocalDateTime now,
                                   int nowDayType,
                                   int targetDayType,
                                   LocalDate targetDate,
                                   int targetHour,
                                   List<OccupancyPattern> patterns) {
        int total = Math.max(lot.getTotalSpaces() == null ? 0 : lot.getTotalSpaces(), 1);
        int free = Math.max(0, Math.min(total, lot.getFreeSpaces() == null ? 0 : lot.getFreeSpaces()));
        boolean open = OpeningHours.isOpenAtHour(lot.getOpenHours(), targetHour);

        List<OccupancyPattern> safePatterns = patterns == null ? List.of() : patterns;
        OccupancyPattern current = find(safePatterns, nowDayType, now.getHour());
        OccupancyPattern target = find(safePatterns, targetDayType, targetHour);

        double actualRate = 1.0d - (double) free / total;
        // 当前小时直接展示实时余位，不拿预测值冒充实时数据。
        if (targetDate.equals(now.toLocalDate()) && targetHour == now.getHour()) {
            return new ForecastResult(free, round4(actualRate), free, free, 1.0d, open,
                    target == null ? 0 : target.getSampleDays());
        }

        double currentBase = current == null ? defaultRate(nowDayType, now.getHour()) : current.getOccupancyRate().doubleValue();
        double targetBase = target == null ? defaultRate(targetDayType, targetHour) : target.getOccupancyRate().doubleValue();
        double residual = clamp((actualRate - currentBase) * RESIDUAL_WEIGHT, -MAX_RESIDUAL, MAX_RESIDUAL);
        double predictedRate = clamp(targetBase + residual, MIN_RATE, MAX_RATE);
        int predictedFree = (int) Math.round(total * (1.0d - predictedRate));
        predictedFree = Math.max(0, Math.min(total, predictedFree));

        int sampleDays = target == null ? 0 : Math.max(0, target.getSampleDays() == null ? 0 : target.getSampleDays());
        long horizonDays = Math.max(0, ChronoUnit.DAYS.between(now.toLocalDate(), targetDate));
        double confidence = 0.66d + 0.16d * Math.min(sampleDays, 30) / 30.0d
                + 0.08d * Math.max(0.0d, 1.0d - Math.min(horizonDays, 14) / 14.0d);
        if (sampleDays == 0) {
            confidence = Math.min(confidence, 0.68d);
        }

        double p = 1.0d - predictedRate;
        int margin = (int) Math.round(1.28d * Math.sqrt(total * p * (1.0d - p))) + 2;
        int low = Math.max(0, predictedFree - margin);
        int high = Math.min(total, predictedFree + margin);
        return new ForecastResult(predictedFree, round4(predictedRate), low, high, round2(confidence), open, sampleDays);
    }

    private OccupancyPattern find(List<OccupancyPattern> patterns, int dayType, int hour) {
        for (OccupancyPattern pattern : patterns) {
            if (pattern.getDayType() != null && pattern.getDayType() == dayType
                    && pattern.getHourSlot() != null && pattern.getHourSlot() == hour
                    && pattern.getOccupancyRate() != null) {
                return pattern;
            }
        }
        return null;
    }

    /**
     * 未匹配到历史样本时的一般曲线：双峰（午后与傍晚）形态，仅用于保证接口可返回合理结果。
     */
    public double defaultRate(int dayType, int hour) {
        int h = Math.max(0, Math.min(23, hour));
        double rate;
        if (dayType == 1) {
            rate = 0.15d + 0.55d * bell(h, 13.0d, 3.5d) + 0.15d * bell(h, 19.0d, 2.5d);
        } else if (dayType == 2) {
            rate = 0.12d + 0.45d * bell(h, 13.5d, 3.8d) + 0.12d * bell(h, 19.0d, 2.5d);
        } else {
            rate = 0.10d + 0.30d * bell(h, 12.5d, 3.0d) + 0.25d * bell(h, 18.0d, 2.5d);
        }
        return clamp(rate, 0.05d, 0.95d);
    }

    private double bell(int hour, double center, double width) {
        double z = (hour - center) / width;
        return Math.exp(-0.5d * z * z);
    }

    private double clamp(double value, double low, double high) {
        return Math.max(low, Math.min(high, value));
    }

    private double round4(double value) {
        return Math.round(value * 10000.0d) / 10000.0d;
    }

    private double round2(double value) {
        return Math.round(value * 100.0d) / 100.0d;
    }
}
