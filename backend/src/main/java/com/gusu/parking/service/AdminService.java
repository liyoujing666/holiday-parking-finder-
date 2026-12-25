package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.common.PageResult;
import com.gusu.parking.dto.AdminLotRequest;
import com.gusu.parking.dto.AdminOverviewVO;
import com.gusu.parking.dto.AdminReportVO;
import com.gusu.parking.dto.HolidayUpsertRequest;
import com.gusu.parking.dto.ReportReviewRequest;
import com.gusu.parking.entity.HolidayCalendar;
import com.gusu.parking.entity.OccupancyPattern;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.entity.ParkingReport;
import com.gusu.parking.mapper.DestinationMapper;
import com.gusu.parking.mapper.FavoriteMapper;
import com.gusu.parking.mapper.HolidayCalendarMapper;
import com.gusu.parking.mapper.OccupancyPatternMapper;
import com.gusu.parking.mapper.ParkingLotMapper;
import com.gusu.parking.mapper.ParkingReportMapper;
import com.gusu.parking.mapper.UserMapper;
import com.gusu.parking.util.OpeningHours;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AdminService {
    private static final Set<String> REPORT_STATUSES = Set.of("PENDING", "APPROVED", "REJECTED");
    private static final Set<String> LOT_STATUSES = Set.of("OPEN", "MAINTENANCE", "CLOSED");
    private static final Set<String> DAY_TYPES = Set.of("HOLIDAY", "WEEKEND", "WORKDAY", "ADJUSTED_WORKDAY");

    private final DestinationMapper destinationMapper;
    private final ParkingLotMapper lotMapper;
    private final ParkingReportMapper reportMapper;
    private final UserMapper userMapper;
    private final FavoriteMapper favoriteMapper;
    private final HolidayCalendarMapper calendarMapper;
    private final OccupancyPatternMapper patternMapper;
    private final ForecastService forecastService;
    private final Clock clock;

    public AdminService(DestinationMapper destinationMapper, ParkingLotMapper lotMapper,
                        ParkingReportMapper reportMapper, UserMapper userMapper, FavoriteMapper favoriteMapper,
                        HolidayCalendarMapper calendarMapper, OccupancyPatternMapper patternMapper,
                        ForecastService forecastService, Clock clock) {
        this.destinationMapper = destinationMapper;
        this.lotMapper = lotMapper;
        this.reportMapper = reportMapper;
        this.userMapper = userMapper;
        this.favoriteMapper = favoriteMapper;
        this.calendarMapper = calendarMapper;
        this.patternMapper = patternMapper;
        this.forecastService = forecastService;
        this.clock = clock;
    }

    public AdminOverviewVO overview() {
        List<ParkingLot> lots = lotMapper.findAll();
        long totalSpaces = 0;
        long totalFree = 0;
        long openLots = 0;
        for (ParkingLot lot : lots) {
            totalSpaces += lot.getTotalSpaces();
            totalFree += lot.getFreeSpaces();
            if ("OPEN".equals(lot.getStatus())) {
                openLots++;
            }
        }
        return new AdminOverviewVO(
                destinationMapper.search(null).size(),
                lots.size(),
                openLots,
                userMapper.countAll(),
                totalSpaces,
                totalFree,
                reportMapper.countPending(),
                reportMapper.countAdmin("APPROVED"),
                favoriteMapper.countAll(),
                reportMapper.findPending(5),
                calendarMapper.findUpcomingRanges(LocalDate.now(clock), 3));
    }

    public PageResult<AdminReportVO> listReports(String status, Integer page, Integer size) {
        String normalized = normalizeStatusFilter(status);
        if (normalized != null && !REPORT_STATUSES.contains(normalized)) {
            throw BusinessException.badRequest("上报状态只能是 PENDING、APPROVED 或 REJECTED");
        }
        int p = PageResult.normalizePage(page);
        int s = PageResult.normalizeSize(size);
        long total = reportMapper.countAdmin(normalized);
        return new PageResult<>(reportMapper.searchAdmin(normalized, (p - 1) * s, s), total, p, s);
    }

    @Transactional
    public void reviewReport(Long reportId, Long reviewerId, ReportReviewRequest request) {
        ParkingReport report = reportMapper.findById(reportId);
        if (report == null) {
            throw BusinessException.notFound("上报记录不存在");
        }
        String target = request.getStatus();
        ParkingLot lot = lotMapper.findById(report.getLotId());
        if (lot == null) {
            throw BusinessException.notFound("上报关联的停车场已不存在");
        }
        if ("APPROVED".equals(target) && report.getReportedFree() > lot.getTotalSpaces()) {
            throw BusinessException.conflict("上报余位超过该停车场总泊位数，无法通过，请驳回或与车主核实");
        }
        String note = request.getReviewNote() == null ? "" : request.getReviewNote().trim();
        // 条件更新只允许处理 PENDING，两个管理员同时审核时只有一个事务能成功。
        int updated = reportMapper.review(reportId, reviewerId, target, note);
        if (updated == 0) {
            throw BusinessException.conflict("该上报已处理，请刷新列表");
        }
        if ("APPROVED".equals(target)) {
            lotMapper.updateFreeSpaces(lot.getId(), report.getReportedFree());
        }
    }

    public PageResult<ParkingLot> listLots(String keyword, String district, String status, Integer page, Integer size) {
        String kw = normalize(keyword);
        String dist = normalize(district);
        String st = normalizeStatusFilter(status);
        if (st != null && !LOT_STATUSES.contains(st)) {
            throw BusinessException.badRequest("停车场运营状态不合法");
        }
        int p = PageResult.normalizePage(page);
        int s = PageResult.normalizeSize(size);
        long total = lotMapper.countSearch(kw, dist, st);
        return new PageResult<>(lotMapper.search(kw, dist, st, (p - 1) * s, s), total, p, s);
    }

    public ParkingLot getLot(Long id) {
        ParkingLot lot = lotMapper.findById(id);
        if (lot == null) {
            throw BusinessException.notFound("停车场不存在");
        }
        return lot;
    }

    @Transactional
    public ParkingLot createLot(AdminLotRequest request) {
        validateLotRequest(request);
        String code = request.getCode().trim();
        if (lotMapper.findByCode(code) != null) {
            throw BusinessException.conflict("停车场编号已存在：" + code);
        }
        ParkingLot lot = new ParkingLot();
        applyRequest(lot, request, true);
        lotMapper.insert(lot);

        // 新停车场没有历史样本：写入默认双峰曲线（sample_days=0），预测服务会根据小样本降低置信度。
        List<OccupancyPattern> patterns = new ArrayList<>(72);
        for (int dayType = 1; dayType <= 3; dayType++) {
            for (int hour = 0; hour < 24; hour++) {
                OccupancyPattern pattern = new OccupancyPattern();
                pattern.setLotId(lot.getId());
                pattern.setDayType(dayType);
                pattern.setHourSlot(hour);
                double rate = Math.max(0.0, Math.min(0.99, forecastService.defaultRate(dayType, hour)));
                pattern.setOccupancyRate(BigDecimal.valueOf(rate).setScale(4, RoundingMode.HALF_UP));
                pattern.setSampleDays(0);
                patterns.add(pattern);
            }
        }
        patternMapper.insertBatch(patterns);
        return lotMapper.findById(lot.getId());
    }

    @Transactional
    public ParkingLot updateLot(Long id, AdminLotRequest request) {
        ParkingLot existing = getLot(id);
        validateLotRequest(request);
        ParkingLot sameCode = lotMapper.findByCode(request.getCode().trim());
        if (sameCode != null && !sameCode.getId().equals(id)) {
            throw BusinessException.conflict("停车场编号已被其他停车场使用：" + request.getCode().trim());
        }
        applyRequest(existing, request, false);
        lotMapper.update(existing);
        return lotMapper.findById(id);
    }

    @Transactional
    public void deleteLot(Long id) {
        getLot(id);
        // 外键 ON DELETE CASCADE 会同步移除其模式、收藏和上报记录。
        lotMapper.deleteById(id);
    }

    public List<HolidayCalendar> listHolidays(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate start = from == null ? LocalDate.of(today.getYear(), 1, 1) : from;
        LocalDate end = to == null ? LocalDate.of(today.getYear() + 1, 12, 31) : to;
        if (end.isBefore(start)) {
            throw BusinessException.badRequest("结束日期不能早于开始日期");
        }
        if (end.isAfter(start.plusYears(3))) {
            throw BusinessException.badRequest("单次查询范围不能超过 3 年");
        }
        return calendarMapper.findBetween(start, end);
    }

    @Transactional
    public HolidayCalendar upsertHoliday(HolidayUpsertRequest request) {
        if (!DAY_TYPES.contains(request.getDayType())) {
            throw BusinessException.badRequest("日期类型不合法");
        }
        String name = request.getHolidayName() == null ? "" : request.getHolidayName().trim();
        String description = request.getDescription() == null ? "" : request.getDescription().trim();
        if ("HOLIDAY".equals(request.getDayType()) && name.isEmpty()) {
            throw BusinessException.badRequest("法定节假日必须填写节日名称");
        }
        HolidayCalendar row = new HolidayCalendar();
        row.setCalendarDate(request.getDate());
        row.setDayType(request.getDayType());
        row.setHolidayName(name);
        row.setDescription(description);
        calendarMapper.upsert(row);
        return calendarMapper.findByDate(request.getDate());
    }

    public void deleteHoliday(LocalDate date) {
        int deleted = calendarMapper.deleteBetween(date, date);
        if (deleted == 0) {
            throw BusinessException.notFound("该日期没有显式登记的日历记录（周末等派生规则无需删除）");
        }
    }

    private void validateLotRequest(AdminLotRequest request) {
        if (!OpeningHours.isWellFormed(request.getOpenHours())) {
            throw BusinessException.badRequest("开放时段格式应为 HH:mm-HH:mm，例如 07:00-22:00，且结束时间需晚于开始时间");
        }
        if (request.getStatus() != null && !LOT_STATUSES.contains(request.getStatus())) {
            throw BusinessException.badRequest("停车场运营状态只能是 OPEN、MAINTENANCE 或 CLOSED");
        }
    }

    private void applyRequest(ParkingLot lot, AdminLotRequest request, boolean creating) {
        int total = request.getTotalSpaces();
        int free = request.getFreeSpaces() == null
                ? (creating ? total : lot.getFreeSpaces())
                : request.getFreeSpaces();
        if (free > total) {
            throw BusinessException.badRequest("当前余位（" + free + "）不能超过总泊位数（" + total + "）");
        }
        lot.setCode(request.getCode().trim());
        lot.setName(request.getName().trim());
        lot.setDistrict(request.getDistrict().trim());
        lot.setAddress(request.getAddress().trim());
        lot.setLongitude(request.getLongitude());
        lot.setLatitude(request.getLatitude());
        lot.setTotalSpaces(total);
        lot.setFreeSpaces(free);
        lot.setPricePerHour(request.getPricePerHour());
        lot.setDailyCap(request.getDailyCap());
        lot.setOpenHours(request.getOpenHours().trim());
        lot.setHasCharging(pick(request.getHasCharging(), creating ? Boolean.FALSE : lot.getHasCharging()));
        lot.setHasAccessible(pick(request.getHasAccessible(), creating ? Boolean.FALSE : lot.getHasAccessible()));
        lot.setHasGuard(pick(request.getHasGuard(), creating ? Boolean.FALSE : lot.getHasGuard()));
        lot.setOperator(pickText(request.getOperator(), creating ? "" : lot.getOperator()));
        lot.setDataSource(pickText(request.getDataSource(), creating ? "后台录入" : lot.getDataSource()));
        lot.setNotice(pickText(request.getNotice(), creating ? "" : lot.getNotice()));
        lot.setStatus(request.getStatus() == null
                ? (creating ? "OPEN" : lot.getStatus())
                : request.getStatus());
    }

    private Boolean pick(Boolean value, Boolean fallback) {
        return value == null ? fallback : value;
    }

    private String pickText(String value, String fallback) {
        return value == null ? fallback : value.trim();
    }

    private String normalizeStatusFilter(String value) {
        String normalized = normalize(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
