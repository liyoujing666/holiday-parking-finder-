package com.gusu.parking.dto;

/**
 * 同一首选停车场在临近整点的预测表现，用于给出可执行的错峰建议。
 */
public record AlternativeArrival(
        int hour,
        String hourLabel,
        String direction,
        int primaryFreeSpaces,
        int primaryFreeRangeLow,
        double confidence,
        int gainSpaces,
        String hint
) {
}
