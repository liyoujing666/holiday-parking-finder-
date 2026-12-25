package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.dto.FavoriteVO;
import com.gusu.parking.entity.Favorite;
import com.gusu.parking.entity.ParkingLot;
import com.gusu.parking.mapper.FavoriteMapper;
import com.gusu.parking.mapper.ParkingLotMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class FavoriteService {
    private final FavoriteMapper favoriteMapper;
    private final ParkingLotMapper parkingLotMapper;

    public FavoriteService(FavoriteMapper favoriteMapper, ParkingLotMapper parkingLotMapper) {
        this.favoriteMapper = favoriteMapper;
        this.parkingLotMapper = parkingLotMapper;
    }

    public List<FavoriteVO> list(Long userId) {
        List<FavoriteVO> result = new ArrayList<>();
        for (Favorite favorite : favoriteMapper.findByUserId(userId)) {
            ParkingLot lot = parkingLotMapper.findById(favorite.getLotId());
            if (lot != null) {
                result.add(new FavoriteVO(favorite.getId(), lot, favorite.getCreatedAt()));
            }
        }
        return result;
    }

    public FavoriteVO add(Long userId, Long lotId) {
        ParkingLot lot = parkingLotMapper.findById(lotId);
        if (lot == null) {
            throw BusinessException.notFound("停车场不存在");
        }
        // 唯一索引 + INSERT IGNORE 保证重复点击不会产生重复收藏。
        favoriteMapper.insert(userId, lotId);
        Favorite saved = favoriteMapper.findOne(userId, lotId);
        return new FavoriteVO(saved.getId(), lot, saved.getCreatedAt());
    }

    public void remove(Long userId, Long lotId) {
        favoriteMapper.delete(userId, lotId);
    }
}
