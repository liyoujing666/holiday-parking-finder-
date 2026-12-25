package com.gusu.parking.controller;

import com.gusu.parking.common.ApiResponse;
import com.gusu.parking.common.PageResult;
import com.gusu.parking.dto.AdminLotRequest;
import com.gusu.parking.dto.AdminOverviewVO;
import com.gusu.parking.dto.AdminReportVO;
import com.gusu.parking.dto.HolidayUpsertRequest;
import com.gusu.parking.dto.ReportReviewRequest;
import com.gusu.parking.entity.HolidayCalendar;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.security.AuthUser;
import com.gusu.parking.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    public ApiResponse<AdminOverviewVO> overview() {
        return ApiResponse.ok(adminService.overview());
    }

    @GetMapping("/reports")
    public ApiResponse<PageResult<AdminReportVO>> reports(@RequestParam(required = false) String status,
                                                          @RequestParam(required = false) Integer page,
                                                          @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(adminService.listReports(status, page, size));
    }

    @PostMapping("/reports/{id}/review")
    public ApiResponse<Void> review(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                    @Valid @RequestBody ReportReviewRequest request) {
        adminService.reviewReport(id, admin.id(), request);
        return ApiResponse.message("审核完成");
    }

    @GetMapping("/lots")
    public ApiResponse<PageResult<ParkingLot>> lots(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String district,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) Integer page,
                                                    @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(adminService.listLots(keyword, district, status, page, size));
    }

    @GetMapping("/lots/{id}")
    public ApiResponse<ParkingLot> lot(@PathVariable Long id) {
        return ApiResponse.ok(adminService.getLot(id));
    }

    @PostMapping("/lots")
    public ApiResponse<ParkingLot> createLot(@Valid @RequestBody AdminLotRequest request) {
        return ApiResponse.ok(adminService.createLot(request));
    }

    @PutMapping("/lots/{id}")
    public ApiResponse<ParkingLot> updateLot(@PathVariable Long id, @Valid @RequestBody AdminLotRequest request) {
        return ApiResponse.ok(adminService.updateLot(id, request));
    }

    @DeleteMapping("/lots/{id}")
    public ApiResponse<Void> deleteLot(@PathVariable Long id) {
        adminService.deleteLot(id);
        return ApiResponse.message("停车场已删除");
    }

    @GetMapping("/holidays")
    public ApiResponse<List<HolidayCalendar>> holidays(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(adminService.listHolidays(from, to));
    }

    @PostMapping("/holidays")
    public ApiResponse<HolidayCalendar> upsertHoliday(@Valid @RequestBody HolidayUpsertRequest request) {
        return ApiResponse.ok(adminService.upsertHoliday(request));
    }

    @DeleteMapping("/holidays/{date}")
    public ApiResponse<Void> deleteHoliday(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        adminService.deleteHoliday(date);
        return ApiResponse.message("已删除该日期的显式日历记录");
    }
}
