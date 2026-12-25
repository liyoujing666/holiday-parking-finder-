package com.gusu.parking.mapper;

import com.gusu.parking.entity.ParkingLot;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ParkingLotMapper {
    ParkingLot findById(@Param("id") Long id);

    ParkingLot findByCode(@Param("code") String code);

    List<ParkingLot> findAll();

    List<ParkingLot> findOpen();

    List<String> findDistricts();

    int insert(ParkingLot lot);

    int update(ParkingLot lot);

    int deleteById(@Param("id") Long id);

    int updateFreeSpaces(@Param("id") Long id, @Param("freeSpaces") int freeSpaces);

    List<ParkingLot> search(@Param("keyword") String keyword,
                            @Param("district") String district,
                            @Param("status") String status,
                            @Param("offset") int offset,
                            @Param("size") int size);

    long countSearch(@Param("keyword") String keyword,
                     @Param("district") String district,
                     @Param("status") String status);
}
