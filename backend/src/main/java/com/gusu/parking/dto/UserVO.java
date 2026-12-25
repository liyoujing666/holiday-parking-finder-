package com.gusu.parking.dto;

import com.gusu.parking.entity.User;

import java.time.LocalDateTime;

public record UserVO(Long id, String username, String nickname, String role, LocalDateTime createdAt) {
    public static UserVO from(User user) {
        return new UserVO(user.getId(), user.getUsername(), user.getNickname(), user.getRole(), user.getCreatedAt());
    }
}
