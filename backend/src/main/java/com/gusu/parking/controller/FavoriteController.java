package com.gusu.parking.controller;

import com.gusu.parking.common.ApiResponse;
import com.gusu.parking.dto.FavoriteVO;
import com.gusu.parking.security.AuthUser;
import com.gusu.parking.service.FavoriteService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {
    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping
    public ApiResponse<List<FavoriteVO>> list(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(favoriteService.list(user.id()));
    }

    @PostMapping("/{lotId}")
    public ApiResponse<FavoriteVO> add(@AuthenticationPrincipal AuthUser user, @PathVariable Long lotId) {
        return ApiResponse.ok(favoriteService.add(user.id(), lotId));
    }

    @DeleteMapping("/{lotId}")
    public ApiResponse<Void> remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long lotId) {
        favoriteService.remove(user.id(), lotId);
        return ApiResponse.message("已取消收藏");
    }
}
