package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.common.PageResult;
import com.gusu.parking.dto.ReportCreateRequest;
import com.gusu.parking.dto.ReportVO;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.entity.ParkingReport;
import com.gusu.parking.mapper.ParkingLotMapper;
import com.gusu.parking.mapper.ParkingReportMapper;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
    private final ParkingReportMapper reportMapper;
    private final ParkingLotMapper lotMapper;

    public ReportService(ParkingReportMapper reportMapper, ParkingLotMapper lotMapper) {
        this.reportMapper = reportMapper;
        this.lotMapper = lotMapper;
    }

    public Long create(Long userId, ReportCreateRequest request) {
        ParkingLot lot = lotMapper.findById(request.getLotId());
        if (lot == null) {
            throw BusinessException.notFound("停车场不存在");
        }
        if (!"OPEN".equals(lot.getStatus())) {
            throw BusinessException.badRequest("该停车场当前未正常开放，暂不接受余位上报");
        }
        if (request.getReportedFree() > lot.getTotalSpaces()) {
            throw BusinessException.badRequest("上报余位不能超过该停车场总泊位数（" + lot.getTotalSpaces() + "）");
        }
        ParkingReport report = new ParkingReport();
        report.setUserId(userId);
        report.setLotId(lot.getId());
        report.setReportedFree(request.getReportedFree());
        report.setRemark(request.getRemark() == null ? "" : request.getRemark().trim());
        reportMapper.insert(report);
        return report.getId();
    }

    public PageResult<ReportVO> mine(Long userId, Integer page, Integer size) {
        int p = PageResult.normalizePage(page);
        int s = PageResult.normalizeSize(size);
        long total = reportMapper.countByUser(userId);
        return new PageResult<>(reportMapper.findByUser(userId, (p - 1) * s, s), total, p, s);
    }
}
