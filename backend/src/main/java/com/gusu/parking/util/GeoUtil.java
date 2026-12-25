package com.gusu.parking.util;

import java.math.BigDecimal;

/**
 * 轻量地理计算。停车推荐没有接入商业路径规划，步行距离由直线距离乘以 1.25 的
 * 道路绕行系数估算，界面与文档均明确标注为“估算”。
 */
public final class GeoUtil {
    private static final double EARTH_RADIUS_METERS = 6_371_000d;
    private static final double WALKING_DETOUR_FACTOR = 1.25d;
    private static final double WALKING_SPEED_METERS_PER_MINUTE = 75d;

    private GeoUtil() {
    }

    public static int estimatedWalkingMeters(BigDecimal lng1, BigDecimal lat1, BigDecimal lng2, BigDecimal lat2) {
        double straight = haversineMeters(lng1.doubleValue(), lat1.doubleValue(), lng2.doubleValue(), lat2.doubleValue());
        return (int) Math.round(straight * WALKING_DETOUR_FACTOR);
    }

    public static int walkingMinutes(int meters) {
        return Math.max(1, (int) Math.round(meters / WALKING_SPEED_METERS_PER_MINUTE));
    }

    private static double haversineMeters(double lng1, double lat1, double lng2, double lat2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }
}
