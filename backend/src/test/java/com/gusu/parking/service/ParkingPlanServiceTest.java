package com.gusu.parking.service;

import com.gusu.parking.dto.AlternativeArrival;
import com.gusu.parking.dto.ForecastResult;
import com.gusu.parking.dto.ParkingPlanVO;
import com.gusu.parking.dto.RecommendationItemVO;
import com.gusu.parking.dto.RecommendationRequest;
import com.gusu.parking.dto.RecommendationResponse;
import com.gusu.parking.entity.Destination;
import com.gusu.parking.entity.ParkingLot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ParkingPlanServiceTest {

    private final RecommendationService recommendationService = mock(RecommendationService.class);
    private final ParkingPlanService planService = new ParkingPlanService(recommendationService);

    @Test
    void planProvidesDifferentBackupAndBestThreePositiveSlots() {
        RecommendationItemVO primary = item(1L, "首选停车场", 30, 20);
        RecommendationItemVO backup = item(2L, "备选停车场", 22, 12);
        RecommendationResponse base = response(10, List.of(primary, backup));
        when(recommendationService.recommend(any())).thenAnswer(invocation -> {
            RecommendationRequest request = invocation.getArgument(0);
            return switch (request.getHour()) {
                case 8 -> response(8, List.of(item(1L, "首选停车场", 35, 24), backup));
                case 9 -> response(9, List.of(item(1L, "首选停车场", 45, 30), backup));
                case 12 -> response(12, List.of(item(1L, "首选停车场", 40, 27), backup));
                case 11 -> response(11, List.of(backup));
                default -> base;
            };
        });

        RecommendationRequest request = new RecommendationRequest();
        request.setDestinationId(7L);
        request.setDate(LocalDate.of(2026, 12, 27));
        request.setHour(10);
        request.setDurationHours(3);
        request.setPreference("BALANCED");
        request.setLimit(3);

        ParkingPlanVO plan = planService.plan(request);

        assertThat(plan.primary().lot().getId()).isEqualTo(1L);
        assertThat(plan.backup().lot().getId()).isEqualTo(2L);
        assertThat(plan.protectionLabel()).isEqualTo("双点保障");
        assertThat(plan.bufferSpaces()).isEqualTo(20);
        assertThat(plan.alternatives()).extracting(AlternativeArrival::hour).containsExactly(9, 12, 8);
        assertThat(plan.alternatives()).extracting(AlternativeArrival::gainSpaces).containsExactly(15, 10, 5);
        assertThat(plan.alternatives().get(0).direction()).isEqualTo("提前1小时");
        assertThat(plan.alternatives().get(1).direction()).isEqualTo("延后2小时");
        assertThat(plan.summary()).contains("首选「首选停车场」", "预测区间 20–40", "备选「备选停车场」", "多 15 个");
        assertThat(plan.actions()).hasSize(3);
        assertThat(plan.headline()).contains("首选「首选停车场」", "备选「备选停车场」");
        // 编排服务给推荐层更多候选，但不能改写调用方传入的展示上限。
        assertThat(request.getLimit()).isEqualTo(3);
    }

    @Test
    void singleCandidateIsProtectedAsOnePointPreparedPlan() {
        RecommendationItemVO primary = item(1L, "唯一车场", 12, 0);
        when(recommendationService.recommend(any())).thenAnswer(invocation -> {
            RecommendationRequest request = invocation.getArgument(0);
            return response(request.getHour(), List.of(primary));
        });

        ParkingPlanVO plan = planService.plan(request(10));

        assertThat(plan.primary().lot().getId()).isEqualTo(1L);
        assertThat(plan.backup()).isNull();
        assertThat(plan.protectionLabel()).isEqualTo("重点准备");
        assertThat(plan.alternatives()).isEmpty();
        assertThat(plan.summary()).contains("单点方案", "下探到 0", "没有预测余位更多");
        assertThat(plan.actions()).anyMatch(action -> action.contains("第二落点"))
                .anyMatch(action -> action.contains("可能降到 0"));
    }

    @Test
    void emptyRecommendationsYieldNoPrimaryAndActionableFallback() {
        when(recommendationService.recommend(any())).thenReturn(response(10, List.of()));

        ParkingPlanVO plan = planService.plan(request(10));

        assertThat(plan.primary()).isNull();
        assertThat(plan.backup()).isNull();
        assertThat(plan.alternatives()).isEmpty();
        assertThat(plan.protectionLabel()).isEqualTo("暂无方案");
        assertThat(plan.headline()).isEqualTo("暂无可执行的停车方案");
        assertThat(plan.actions()).hasSize(2);
        assertThat(plan.bufferSpaces()).isZero();
    }

    private static RecommendationRequest request(int hour) {
        RecommendationRequest request = new RecommendationRequest();
        request.setDestinationId(7L);
        request.setDate(LocalDate.of(2026, 12, 27));
        request.setHour(hour);
        request.setDurationHours(3);
        request.setLimit(3);
        return request;
    }

    private static RecommendationItemVO item(long id, String name, int free, int low) {
        ParkingLot lot = new ParkingLot();
        lot.setId(id);
        lot.setName(name);
        return new RecommendationItemVO(lot, 300, 5, BigDecimal.valueOf(12), false,
                new ForecastResult(free, 0.4, low, free + 10, 0.9, true, 30),
                80, 70, 60, 75, List.of("理由"));
    }

    private static RecommendationResponse response(int hour, List<RecommendationItemVO> items) {
        Destination destination = new Destination();
        destination.setId(7L);
        destination.setName("拙政园");
        return new RecommendationResponse(destination, LocalDate.of(2026, 12, 27), "周日", "WEEKEND",
                "周末休息日", null, "测试", hour, String.format("%02d:00", hour), 3,
                LocalDateTime.of(2026, 12, 24, 12, 0), "BALANCED", "均衡推荐", "说明",
                1500, false, false, 0, BigDecimal.valueOf(0.25), BigDecimal.valueOf(0.3),
                BigDecimal.valueOf(0.45), 37, Math.max(2, items.size()), items, "摘要");
    }
}
