package com.gusu.parking.controller;

import com.gusu.parking.common.ApiResponse;
import com.gusu.parking.common.PageResult;
import com.gusu.parking.dto.ReportCreateRequest;
import com.gusu.parking.dto.ReportVO;
import com.gusu.parking.security.AuthUser;
import com.gusu.parking.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    public ApiResponse<Long> create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ReportCreateRequest request) {
        return ApiResponse.ok(reportService.create(user.id(), request));
    }

    @GetMapping("/mine")
    public ApiResponse<PageResult<ReportVO>> mine(@AuthenticationPrincipal AuthUser user,
                                                  @RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(reportService.mine(user.id(), page, size));
    }
}
