package com.gusu.parking.controller;

import com.gusu.parking.common.ApiResponse;
import com.gusu.parking.dto.AuthResponse;
import com.gusu.parking.dto.LoginRequest;
import com.gusu.parking.dto.RegisterRequest;
import com.gusu.parking.dto.UserVO;
import com.gusu.parking.security.AuthUser;
import com.gusu.parking.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ApiResponse<UserVO> me(@AuthenticationPrincipal AuthUser authUser) {
        return ApiResponse.ok(authService.currentUser(authUser));
    }
}
