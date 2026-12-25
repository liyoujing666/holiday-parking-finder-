package com.gusu.parking.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Favorite {
    private Long id;
    private Long userId;
    private Long lotId;
    private LocalDateTime createdAt;
}
