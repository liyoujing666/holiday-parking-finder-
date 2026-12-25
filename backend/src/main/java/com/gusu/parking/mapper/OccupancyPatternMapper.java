package com.gusu.parking.mapper;

import com.gusu.parking.entity.OccupancyPattern;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface OccupancyPatternMapper {
    List<OccupancyPattern> findByLotAndDayTypes(@Param("lotId") Long lotId,
                                               @Param("dayTypes") List<Integer> dayTypes);

    List<OccupancyPattern> findByLotIdsAndDayTypes(@Param("lotIds") List<Long> lotIds,
                                                   @Param("dayTypes") List<Integer> dayTypes);

    int insertBatch(@Param("list") List<OccupancyPattern> list);
}
