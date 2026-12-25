package com.gusu.parking.controller;

import com.gusu.parking.common.ApiResponse;
import com.gusu.parking.dto.ParkingPlanVO;
import com.gusu.parking.dto.RecommendationRequest;
import com.gusu.parking.service.ParkingPlanService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/plans")
public class ParkingPlanController {
    private final ParkingPlanService parkingPlanService;

    public ParkingPlanController(ParkingPlanService parkingPlanService) {
        this.parkingPlanService = parkingPlanService;
    }

    @PostMapping("/parking")
    public ApiResponse<ParkingPlanVO> plan(@Valid @RequestBody RecommendationRequest request) {
        return ApiResponse.ok(parkingPlanService.plan(request));
    }
}
