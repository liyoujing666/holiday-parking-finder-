package com.gusu.parking.common;

import java.util.List;

public record PageResult<T>(List<T> records, long total, int page, int size) {

    public static int normalizePage(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    public static int normalizeSize(Integer size) {
        if (size == null || size < 1) {
            return 10;
        }
        return Math.min(size, 50);
    }
}
