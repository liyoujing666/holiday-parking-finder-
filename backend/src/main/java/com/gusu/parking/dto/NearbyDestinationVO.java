package com.gusu.parking.dto;

import com.gusu.parking.entity.Destination;

public record NearbyDestinationVO(
        Destination destination,
        int distanceMeters,
        int walkingMinutes
) {
}
