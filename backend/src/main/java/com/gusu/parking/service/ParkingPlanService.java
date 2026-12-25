package com.gusu.parking.service;

import com.gusu.parking.dto.AlternativeArrival;
import com.gusu.parking.dto.ParkingPlanVO;
import com.gusu.parking.dto.RecommendationItemVO;
import com.gusu.parking.dto.RecommendationRequest;
import com.gusu.parking.dto.RecommendationResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 在原有可解释推荐之上增加“双保险”编排：首选、备选、错峰整点与行动清单。
 * 该服务不引入新的评分黑盒：备选沿用同一排序，错峰仅重算同一个首选车场在临近整点的预测。
 */
@Service
public class ParkingPlanService {
    private static final int SEARCH_HOURS_EACH_SIDE = 2;
    private static final int MAX_ALTERNATIVES = 3;

    private final RecommendationService recommendationService;

    public ParkingPlanService(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    public ParkingPlanVO plan(RecommendationRequest request) {
        RecommendationRequest baseRequest = copy(request);
        // 足量取回，便于在首选之外取得真正的第二选择。
        baseRequest.setLimit(10);
        RecommendationResponse base = recommendationService.recommend(baseRequest);
        RecommendationItemVO primary = base.recommendations().isEmpty() ? null : base.recommendations().get(0);
        RecommendationItemVO backup = primary == null ? null : secondChoice(base.recommendations(), primary);
        List<AlternativeArrival> alternatives = primary == null
                ? List.of()
                : alternatives(request, base, primary);

        int bufferSpaces = primary == null ? 0 : primary.forecast().freeRangeLow();
        String protectionLabel = primary == null ? "暂无方案" : backup == null ? "重点准备" : "双点保障";
        String headline;
        if (primary == null) {
            headline = "暂无可执行的停车方案";
        } else if (backup == null) {
            headline = "当前只有一个符合硬条件的选择";
        } else {
            headline = "首选「" + primary.lot().getName() + "」＋ 备选「" + backup.lot().getName() + "」";
        }
        String summary = summary(base, primary, backup, alternatives);
        List<String> actions = actions(base, primary, backup, alternatives);
        return new ParkingPlanVO(base.destination(), base.date(), base.weekdayLabel(), base.dayType(),
                base.dayTypeLabel(), base.holidayName(), base.hour(), base.hourLabel(), base.durationHours(),
                base.preference(), base.preferenceLabel(), base.evaluatedCount(), base.candidateCount(),
                primary, backup, alternatives, bufferSpaces, protectionLabel, headline, summary, actions,
                base.generatedAt());
    }

    private RecommendationItemVO secondChoice(List<RecommendationItemVO> items, RecommendationItemVO primary) {
        return items.stream()
                .filter(item -> !item.lot().getId().equals(primary.lot().getId()))
                .findFirst()
                .orElse(null);
    }

    private List<AlternativeArrival> alternatives(RecommendationRequest request, RecommendationResponse base,
                                                  RecommendationItemVO primary) {
        int requestedHour = base.hour();
        boolean today = base.date().equals(base.generatedAt().toLocalDate());
        int earliest = today ? base.generatedAt().getHour() : 0;
        List<AlternativeArrival> candidates = new ArrayList<>();
        for (int delta = -SEARCH_HOURS_EACH_SIDE; delta <= SEARCH_HOURS_EACH_SIDE; delta++) {
            if (delta == 0) {
                continue;
            }
            int hour = requestedHour + delta;
            if (hour < 0 || hour > 23 || hour < earliest) {
                continue;
            }
            RecommendationRequest alternativeRequest = copy(request);
            alternativeRequest.setHour(hour);
            alternativeRequest.setLimit(10);
            RecommendationResponse alternative = recommendationService.recommend(alternativeRequest);
            RecommendationItemVO sameLot = alternative.recommendations().stream()
                    .filter(item -> item.lot().getId().equals(primary.lot().getId()))
                    .findFirst().orElse(null);
            if (sameLot == null) {
                continue;
            }
            int gain = sameLot.forecast().predictedFreeSpaces() - primary.forecast().predictedFreeSpaces();
            if (gain <= 0) {
                continue;
            }
            int distance = Math.abs(delta);
            String direction = delta < 0 ? "提前" + distance + "小时" : "延后" + distance + "小时";
            String hint = String.format("若行程允许，%s（%02d:00）到首选预计有 %d 个空位，较所选时段多 %d 个。",
                    direction, hour, sameLot.forecast().predictedFreeSpaces(), gain);
            candidates.add(new AlternativeArrival(hour, String.format("%02d:00", hour), direction,
                    sameLot.forecast().predictedFreeSpaces(), sameLot.forecast().freeRangeLow(),
                    sameLot.forecast().confidence(), gain, hint));
        }
        candidates.sort(Comparator.comparingInt(AlternativeArrival::gainSpaces).reversed()
                .thenComparingInt(item -> Math.abs(item.hour() - requestedHour))
                .thenComparingInt(AlternativeArrival::hour));
        return List.copyOf(candidates.subList(0, Math.min(MAX_ALTERNATIVES, candidates.size())));
    }

    private String summary(RecommendationResponse base, RecommendationItemVO primary, RecommendationItemVO backup,
                           List<AlternativeArrival> alternatives) {
        if (primary == null) {
            return "在所选日期、时段与硬条件下没有可推荐的停车场。可放宽步行距离、取消部分设施要求或改选另一个时段。";
        }
        var forecast = primary.forecast();
        StringBuilder text = new StringBuilder(String.format(
                "共评估 %d 个开放车场，%d 个通过硬条件。首选「%s」预计 %02d:00 有 %d 个空位（预测区间 %d–%d，置信度 %d%%）。",
                base.evaluatedCount(), base.candidateCount(), primary.lot().getName(), base.hour(),
                forecast.predictedFreeSpaces(), forecast.freeRangeLow(), forecast.freeRangeHigh(),
                Math.round(forecast.confidence() * 100)));
        if (backup != null) {
            text.append(String.format("备选「%s」同一时段预计有 %d 个空位，仍满足本次全部硬条件。",
                    backup.lot().getName(), backup.forecast().predictedFreeSpaces()));
        } else {
            text.append("符合条件的第二个车场不存在，当前是单点方案，请出发前复核实时余位。");
        }
        if (forecast.freeRangeLow() == 0) {
            text.append("首选的预测区间下探到 0，热门时段请保留备选。 ");
        }
        if (!alternatives.isEmpty()) {
            text.append("同车场错峰：" + alternatives.get(0).hint());
        } else {
            text.append("所选整点前后两小时内，同一首选车场没有预测余位更多的整点，建议按原计划并保留备选。");
        }
        return text.toString().trim();
    }

    private List<String> actions(RecommendationResponse base, RecommendationItemVO primary,
                                 RecommendationItemVO backup, List<AlternativeArrival> alternatives) {
        List<String> actions = new ArrayList<>();
        if (primary == null) {
            actions.add("将步行上限放宽一些，或取消充电、无障碍等非必要筛选。");
            actions.add("换一个临近整点重新生成方案，或改用“出行助手”检查是否有未识别的偏好。");
            return actions;
        }
        actions.add(String.format("出发前先看「%s」实时余位；按 %02d:00 前后到达，若现场排队，直接启用备选。",
                primary.lot().getName(), base.hour()));
        if (backup != null) {
            actions.add(String.format("把「%s」加入收藏作为第二落点；它离%s约 %d 米，预计 %02d:00 有 %d 个空位，置信度 %d%%。",
                    backup.lot().getName(), base.destination().getName(), backup.distanceMeters(), base.hour(),
                    backup.forecast().predictedFreeSpaces(), Math.round(backup.forecast().confidence() * 100)));
        } else {
            actions.add("当前没有同等条件下的第二落点。请提前出发，并在途中查看实时余位后再决定是否到场。");
        }
        if (primary.forecast().freeRangeLow() == 0) {
            actions.add("首选预测区间可能降到 0 个空位，不要把首选当作唯一计划。");
        }
        if (!alternatives.isEmpty()) {
            AlternativeArrival best = alternatives.get(0);
            actions.add(best.hint() + "错峰前请再次确认营业时段与实时余位。");
        } else {
            actions.add("所选时段已是首选车场在前后两小时内的预测高位，仍建议出发前复核实时数据。");
        }
        return actions;
    }

    private RecommendationRequest copy(RecommendationRequest source) {
        RecommendationRequest target = new RecommendationRequest();
        target.setDestinationId(source.getDestinationId());
        target.setDate(source.getDate());
        target.setHour(source.getHour());
        target.setDurationHours(source.getDurationHours());
        target.setPreference(source.getPreference());
        target.setMaxWalkMeters(source.getMaxWalkMeters());
        target.setRequireCharging(source.getRequireCharging());
        target.setRequireAccessible(source.getRequireAccessible());
        target.setMinFreeSpaces(source.getMinFreeSpaces());
        target.setLimit(source.getLimit());
        return target;
    }
}
