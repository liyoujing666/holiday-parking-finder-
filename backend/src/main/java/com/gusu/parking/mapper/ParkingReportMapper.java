package com.gusu.parking.mapper;

import com.gusu.parking.dto.AdminReportVO;
import com.gusu.parking.dto.PublicReportVO;
import com.gusu.parking.dto.ReportVO;
import com.gusu.parking.entity.ParkingReport;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ParkingReportMapper {
    int insert(ParkingReport report);

    ParkingReport findById(@Param("id") Long id);

    List<ReportVO> findByUser(@Param("userId") Long userId, @Param("offset") int offset, @Param("size") int size);

    long countByUser(@Param("userId") Long userId);

    List<AdminReportVO> searchAdmin(@Param("status") String status, @Param("offset") int offset, @Param("size") int size);

    long countAdmin(@Param("status") String status);

    List<AdminReportVO> findPending(@Param("limit") int limit);

    long countPending();

    List<PublicReportVO> findApprovedByLot(@Param("lotId") Long lotId, @Param("limit") int limit);

    int review(@Param("id") Long id,
               @Param("reviewerId") Long reviewerId,
               @Param("status") String status,
               @Param("reviewNote") String reviewNote);
}
