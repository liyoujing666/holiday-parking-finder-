package com.gusu.parking.mapper;

import com.gusu.parking.entity.Favorite;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface FavoriteMapper {
    List<Favorite> findByUserId(@Param("userId") Long userId);

    Favorite findOne(@Param("userId") Long userId, @Param("lotId") Long lotId);

    int insert(@Param("userId") Long userId, @Param("lotId") Long lotId);

    int delete(@Param("userId") Long userId, @Param("lotId") Long lotId);

    long countAll();
}
