package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.dto.AssistantCriteria;
import com.gusu.parking.dto.AssistantRequest;
import com.gusu.parking.dto.AssistantResponse;
import com.gusu.parking.dto.HolidayRangeVO;
import com.gusu.parking.dto.RecommendationRequest;
import com.gusu.parking.dto.RecommendationResponse;
import com.gusu.parking.entity.Destination;
import com.gusu.parking.mapper.DestinationMapper;
import com.gusu.parking.mapper.HolidayCalendarMapper;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 规则驱动的中文停车需求解析器，不调用外部大模型、不依赖在线 AI 服务。
 * 只把识别到的地点、日期、时段、时长和偏好交给推荐引擎；无法识别的需求会明确说明，不编造能力。
 */
@Service
public class AssistantService {
    private static final Pattern CLOCK = Pattern.compile("(?:(上午|早上|凌晨|中午|下午|傍晚|晚上))?\\s*(\\d{1,2})[:：](\\d{2})");
    private static final Pattern DIAN = Pattern.compile("(?:(上午|早上|凌晨|中午|下午|傍晚|晚上))?\\s*(\\d{1,2}|[一二两三四五六七八九十]{1,3})\\s*[点时](?:半|一刻|三刻)?");
    private static final Pattern HOURS = Pattern.compile("(\\d{1,2}|[一二两三四五六七八九十]{1,3})\\s*个?小时");
    private static final Pattern MONTH_DAY = Pattern.compile("(\\d{1,2})月(\\d{1,2})[日号]?");
    private static final Pattern WEEKDAY = Pattern.compile("(下)?(?:周|星期|礼拜)([一二三四五六日天])");
    private static final Pattern METERS = Pattern.compile("(?:不超过|控制在|最多)?\\s*(\\d{2,4})\\s*米(?:以内|之内|内|左右)?");
    private static final DateTimeFormatter MONTH_DAY_LABEL = DateTimeFormatter.ofPattern("M月d日");
    private static final Map<String, String> HOLIDAY_WORDS = new LinkedHashMap<>();

    static {
        HOLIDAY_WORDS.put("元旦", "元旦");
        HOLIDAY_WORDS.put("春节", "春节");
        HOLIDAY_WORDS.put("过年", "春节");
        HOLIDAY_WORDS.put("清明", "清明节");
        HOLIDAY_WORDS.put("劳动节", "劳动节");
        HOLIDAY_WORDS.put("五一", "劳动节");
        HOLIDAY_WORDS.put("端午", "端午节");
        HOLIDAY_WORDS.put("中秋", "中秋节");
        HOLIDAY_WORDS.put("国庆", "国庆节");
        HOLIDAY_WORDS.put("十一", "国庆节");
    }

    private static final Map<String, Integer> WEEKDAY_NUMBERS = Map.of(
            "一", 1, "二", 2, "三", 3, "四", 4, "五", 5, "六", 6, "日", 7, "天", 7);

    private final DestinationMapper destinationMapper;
    private final HolidayCalendarMapper holidayCalendarMapper;
    private final CalendarService calendarService;
    private final RecommendationService recommendationService;
    private final Clock clock;

    public AssistantService(DestinationMapper destinationMapper, HolidayCalendarMapper holidayCalendarMapper,
                            CalendarService calendarService, RecommendationService recommendationService, Clock clock) {
        this.destinationMapper = destinationMapper;
        this.holidayCalendarMapper = holidayCalendarMapper;
        this.calendarService = calendarService;
        this.recommendationService = recommendationService;
        this.clock = clock;
    }

    public AssistantResponse interpret(AssistantRequest request) {
        String text = request.getMessage().trim();
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        AssistantCriteria criteria = new AssistantCriteria();
        criteria.setOriginalText(text);

        Destination destination = findDestination(text);
        if (destination == null) {
            criteria.setInterpretation("未识别到系统收录的目的地");
            criteria.getAssumptions().add("可以说“明天下午2点去拙政园，想少走路，停4小时”");
            return new AssistantResponse(false,
                    "我还没识别出具体目的地。请告诉我你要去苏州的哪个地方，比如拙政园、苏州博物馆、平江路、苏州中心或山塘街。",
                    criteria, null);
        }
        criteria.setDestination(destination);
        criteria.setDestinationKeyword(destination.getName());

        // ---------- 日期 ----------
        ResolvedDate resolvedDate = resolveDate(text, today);
        criteria.setDate(resolvedDate.date());
        criteria.setDateAssumed(resolvedDate.assumed());
        criteria.setDateLabel(formatDate(resolvedDate.date()));
        if (resolvedDate.assumption() != null) {
            criteria.getAssumptions().add(resolvedDate.assumption());
        }

        // ---------- 时段 ----------
        Integer hour = parseHour(text);
        boolean wantsNow = containsAny(text, "现在", "此刻", "马上", "当前时段");
        if (hour != null && hour >= 0 && hour <= 23) {
            criteria.setHourAssumed(false);
        } else if (wantsNow) {
            hour = now.getHour();
            criteria.setHourAssumed(false);
        } else {
            hour = resolvedDate.date().equals(today) ? now.getHour() : 10;
            criteria.setHourAssumed(true);
            criteria.getAssumptions().add("未说明到达时间，先按 " + String.format("%02d:00", hour) + " 查询");
        }
        criteria.setHour(hour);
        criteria.setHourLabel(String.format("%02d:00", hour));

        // ---------- 停留时长 ----------
        Integer hours = parseHours(text);
        if (hours != null && hours >= 1 && hours <= 24) {
            criteria.setDurationHours(hours);
            criteria.setDurationAssumed(false);
        } else if (text.contains("半天")) {
            criteria.setDurationHours(4);
            criteria.setDurationAssumed(true);
            criteria.getAssumptions().add("按半天≈4小时估算停留时长");
        } else if (text.contains("一天") || text.contains("整天")) {
            criteria.setDurationHours(8);
            criteria.setDurationAssumed(true);
            criteria.getAssumptions().add("按一天≈8小时估算停留时长");
        } else {
            criteria.setDurationHours(4);
            criteria.setDurationAssumed(true);
            criteria.getAssumptions().add("未说明停留时长，先按 4 小时估算停车费");
        }

        // ---------- 偏好 ----------
        boolean wantsNear = containsAny(text, "少走路", "少走", "不想走", "走不动", "近一点", "近些", "离得近", "越近越好",
                "离目的地近", "老人", "长辈", "带娃", "小孩", "孩子", "腿脚");
        boolean wantsCheap = containsAny(text, "便宜", "省钱", "实惠", "性价比", "预算有限", "预算不多", "价格低", "费用低");
        boolean wantsAvailability = containsAny(text, "好停", "好找车位", "空位多", "车位多", "容易停", "不排队", "余位多");
        RecommendationService.Preference preference;
        if (wantsNear) {
            preference = RecommendationService.Preference.DISTANCE;
            criteria.setPreferenceLabel("少走路优先");
        } else if (wantsCheap) {
            preference = RecommendationService.Preference.PRICE;
            criteria.setPreferenceLabel("价格实惠优先");
        } else if (wantsAvailability) {
            preference = RecommendationService.Preference.AVAILABILITY;
            criteria.setPreferenceLabel("空位充足优先");
        } else {
            preference = RecommendationService.Preference.BALANCED;
            criteria.setPreferenceLabel("均衡推荐");
            criteria.getAssumptions().add("未说明排序偏好，默认按均衡推荐排序");
        }
        criteria.setPreference(preference.name());
        criteria.setPreferenceLabel(preference.label);

        // ---------- 距离上限、设施与其他需求 ----------
        int maxWalk = wantsNear ? 2000 : 3000;
        Matcher meterMatcher = METERS.matcher(text);
        if (meterMatcher.find()) {
            int parsed = Integer.parseInt(meterMatcher.group(1));
            if (parsed >= 300 && parsed <= 10000) {
                maxWalk = parsed;
                criteria.getRecognizedNeeds().add("步行不超过 " + parsed + " 米（估算）");
            }
        }
        criteria.setMaxWalkMeters(maxWalk);

        if (containsAny(text, "充电桩", "充电", "电车", "新能源")) {
            criteria.setRequireCharging(true);
            criteria.getRecognizedNeeds().add("配备充电桩");
        }
        if (containsAny(text, "无障碍", "轮椅")) {
            criteria.setRequireAccessible(true);
            criteria.getRecognizedNeeds().add("有无障碍车位");
        }
        if (containsAny(text, "厕所", "卫生间", "洗手间", "公厕", "如厕")) {
            criteria.getUnsupportedNeeds().add("公共卫生间");
        }
        if (containsAny(text, "母婴室")) {
            criteria.getUnsupportedNeeds().add("母婴室");
        }
        if (containsAny(text, "加油站")) {
            criteria.getUnsupportedNeeds().add("加油站");
        }
        if (containsAny(text, "洗车")) {
            criteria.getUnsupportedNeeds().add("洗车服务");
        }

        StringBuilder interpretation = new StringBuilder();
        interpretation.append(criteria.getDateLabel()).append(" ").append(criteria.getHourLabel())
                .append(" 到达「").append(destination.getName()).append("」，停留 ").append(criteria.getDurationHours())
                .append(" 小时，").append(criteria.getPreferenceLabel()).append("，步行上限 ").append(maxWalk).append(" 米");
        if (criteria.isRequireCharging()) {
            interpretation.append("，需有充电桩");
        }
        if (criteria.isRequireAccessible()) {
            interpretation.append("，需有无障碍车位");
        }
        criteria.setInterpretation(interpretation.toString());

        RecommendationRequest recRequest = new RecommendationRequest();
        recRequest.setDestinationId(destination.getId());
        recRequest.setDate(criteria.getDate());
        recRequest.setHour(criteria.getHour());
        recRequest.setDurationHours(criteria.getDurationHours());
        recRequest.setPreference(criteria.getPreference());
        recRequest.setMaxWalkMeters(maxWalk);
        recRequest.setRequireCharging(criteria.isRequireCharging());
        recRequest.setRequireAccessible(criteria.isRequireAccessible());
        recRequest.setLimit(3);

        String prefix = "已理解：" + criteria.getDateLabel() + " " + criteria.getHourLabel() + " 到达「" + destination.getName()
                + "」，停留 " + criteria.getDurationHours() + " 小时，按「" + preference.label + "」比较。";
        StringBuilder reply = new StringBuilder(prefix);
        if (!criteria.getAssumptions().isEmpty()) {
            reply.append(" 说明：").append(String.join("；", criteria.getAssumptions())).append("。");
        }
        if (!criteria.getUnsupportedNeeds().isEmpty()) {
            reply.append(" 你提到的“").append(String.join("、", criteria.getUnsupportedNeeds()))
                    .append("”在现有数据中没有对应字段，本次不纳入筛选，也不会编造此类信息。");
        }
        RecommendationResponse recommendation;
        try {
            recommendation = recommendationService.recommend(recRequest);
            reply.append(" ").append(recommendation.summary()).append("。");
        } catch (BusinessException ex) {
            reply.append(" ").append(ex.getMessage()).append("。请换一个未来时间再试。");
            return new AssistantResponse(true, reply.toString(), criteria, null);
        }
        return new AssistantResponse(true, reply.toString(), criteria, recommendation);
    }

    private Destination findDestination(String text) {
        Destination best = null;
        int bestLength = 0;
        for (Destination destination : destinationMapper.search(null)) {
            List<String> words = new ArrayList<>();
            words.add(destination.getName());
            if (destination.getAliases() != null) {
                for (String alias : destination.getAliases().split("\\|")) {
                    if (!alias.isBlank()) {
                        words.add(alias.trim());
                    }
                }
            }
            for (String word : words) {
                if (word.length() >= 2 && text.contains(word) && word.length() > bestLength) {
                    best = destination;
                    bestLength = word.length();
                }
            }
        }
        return best;
    }

    private ResolvedDate resolveDate(String text, LocalDate today) {
        Matcher monthDay = MONTH_DAY.matcher(text);
        if (monthDay.find()) {
            try {
                int month = Integer.parseInt(monthDay.group(1));
                int day = Integer.parseInt(monthDay.group(2));
                LocalDate date = LocalDate.of(today.getYear(), month, day);
                if (date.isBefore(today)) {
                    date = LocalDate.of(today.getYear() + 1, month, day);
                }
                return new ResolvedDate(date, false, null);
            } catch (RuntimeException ignored) {
                // 非法月日交给后续规则或默认日期处理，不编造日期。
            }
        }
        for (Map.Entry<String, String> entry : HOLIDAY_WORDS.entrySet()) {
            if (!text.contains(entry.getKey())) {
                continue;
            }
            String holidayName = entry.getValue();
            String matchedWord = entry.getKey();
            List<HolidayRangeVO> ranges = holidayCalendarMapper.findUpcomingRanges(today, 30);
            if (ranges != null) {
                for (HolidayRangeVO range : ranges) {
                    if (holidayName.equals(range.getHolidayName())) {
                        return new ResolvedDate(range.getStartDate(), false,
                                "按「" + matchedWord + "」假期首日查询");
                    }
                }
            }
            LocalDate next = calendarService.nextHoliday(today).date();
            return new ResolvedDate(next, false, "「" + holidayName + "」暂未登记，按最近的法定节假日查询");
        }
        if (text.contains("大后天")) {
            return new ResolvedDate(today.plusDays(3), false, null);
        }
        if (text.contains("后天")) {
            return new ResolvedDate(today.plusDays(2), false, null);
        }
        if (text.contains("明天")) {
            return new ResolvedDate(today.plusDays(1), false, null);
        }
        if (text.contains("周末")) {
            LocalDate date = today;
            while (date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY) {
                date = date.plusDays(1);
            }
            if (!date.equals(today)) {
                return new ResolvedDate(date, false, "按最近的周末 " + formatDate(date) + " 查询");
            }
            return new ResolvedDate(date, false, null);
        }
        Matcher weekday = WEEKDAY.matcher(text);
        if (weekday.find()) {
            boolean nextWeek = weekday.group(1) != null;
            int target = WEEKDAY_NUMBERS.get(weekday.group(2));
            LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LocalDate date = nextWeek ? monday.plusWeeks(1).plusDays(target - 1) : today.plusDays((target - today.getDayOfWeek().getValue() + 7) % 7);
            return new ResolvedDate(date, false, null);
        }
        if (containsAny(text, "今天", "今日", "现在", "此刻", "马上")) {
            return new ResolvedDate(today, false, null);
        }
        return new ResolvedDate(today, true, "未说明出行日期，先按今天查询");
    }

    private Integer parseHour(String text) {
        Matcher clockMatcher = CLOCK.matcher(text);
        if (clockMatcher.find()) {
            int h = parseIntChinese(clockMatcher.group(2));
            if (h >= 0 && h <= 23) {
                return adjustHour(h, clockMatcher.group(1));
            }
        }
        Matcher dianMatcher = DIAN.matcher(text);
        if (dianMatcher.find()) {
            int h = parseIntChinese(dianMatcher.group(2));
            if (h >= 0 && h <= 23) {
                return adjustHour(h, dianMatcher.group(1));
            }
        }
        return null;
    }

    private int adjustHour(int hour, String period) {
        if (period == null) {
            return hour;
        }
        switch (period) {
            case "下午", "傍晚", "晚上" -> {
                if (hour < 12) {
                    return hour + 12;
                }
            }
            case "中午" -> {
                if (hour >= 1 && hour <= 5) {
                    return hour + 12;
                }
            }
            case "上午", "早上", "凌晨" -> {
                if (hour == 12) {
                    return 0;
                }
            }
            default -> {
                return hour;
            }
        }
        return hour;
    }

    private Integer parseHours(String text) {
        Matcher matcher = HOURS.matcher(text);
        if (matcher.find()) {
            int parsed = parseIntChinese(matcher.group(1));
            return parsed >= 1 && parsed <= 24 ? parsed : null;
        }
        return null;
    }

    private int parseIntChinese(String raw) {
        try {
            if (raw.matches("\\d+")) {
                return Integer.parseInt(raw);
            }
            Map<Character, Integer> digits = Map.of('一', 1, '二', 2, '两', 2, '三', 3, '四', 4,
                    '五', 5, '六', 6, '七', 7, '八', 8, '九', 9);
            int tenIndex = raw.indexOf('十');
            if (tenIndex >= 0) {
                int tens = tenIndex == 0 ? 1 : digits.getOrDefault(raw.charAt(0), 0);
                int ones = tenIndex == raw.length() - 1 ? 0 : digits.getOrDefault(raw.charAt(tenIndex + 1), 0);
                return tens * 10 + ones;
            }
            return raw.length() == 1 ? digits.getOrDefault(raw.charAt(0), -1) : -1;
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    private String formatDate(LocalDate date) {
        return date.format(MONTH_DAY_LABEL) + "（" + calendarService.weekdayLabel(date) + "，" + date + "）";
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private record ResolvedDate(LocalDate date, boolean assumed, String assumption) {
    }
}
