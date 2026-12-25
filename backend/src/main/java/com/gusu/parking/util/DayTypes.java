package com.gusu.parking.util;

public final class DayTypes {
    public static final String HOLIDAY = "HOLIDAY";
    public static final String WEEKEND = "WEEKEND";
    public static final String WORKDAY = "WORKDAY";
    public static final String ADJUSTED_WORKDAY = "ADJUSTED_WORKDAY";

    private DayTypes() {
    }

    public static String label(String dayType) {
        return switch (dayType == null ? "" : dayType) {
            case HOLIDAY -> "法定节假日";
            case WEEKEND -> "周末休息日";
            case ADJUSTED_WORKDAY -> "调休上班日";
            case WORKDAY -> "工作日";
            default -> "未知日期类型";
        };
    }

    public static boolean isRestDay(String dayType) {
        return HOLIDAY.equals(dayType) || WEEKEND.equals(dayType);
    }

    /** 映射到占用率样本的日类型：1 节假日、2 周末、3 工作日（含调休上班）。 */
    public static int patternType(String dayType) {
        if (HOLIDAY.equals(dayType)) {
            return 1;
        }
        if (WEEKEND.equals(dayType)) {
            return 2;
        }
        return 3;
    }
}
