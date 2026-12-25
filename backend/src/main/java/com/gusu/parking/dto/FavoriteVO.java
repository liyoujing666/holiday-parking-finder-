package com.gusu.parking.dto;

import com.gusu.parking.entity.ParkingLot;

import java.time.LocalDateTime;

public record FavoriteVO(Long id, ParkingLot lot, LocalDateTime createdAt) {
}
