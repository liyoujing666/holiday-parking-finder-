package com.gusu.parking.mapper;

import com.gusu.parking.entity.Destination;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DestinationMapper {
    Destination findById(@Param("id") Long id);

    List<Destination> search(@Param("keyword") String keyword);
}
