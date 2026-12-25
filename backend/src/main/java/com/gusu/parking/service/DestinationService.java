package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.entity.Destination;
import com.gusu.parking.mapper.DestinationMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DestinationService {
    private final DestinationMapper destinationMapper;

    public DestinationService(DestinationMapper destinationMapper) {
        this.destinationMapper = destinationMapper;
    }

    public List<Destination> search(String keyword) {
        String normalized = keyword == null ? null : keyword.trim();
        if (normalized != null && normalized.length() > 40) {
            throw BusinessException.badRequest("搜索关键词不能超过 40 个字符");
        }
        return destinationMapper.search(normalized == null || normalized.isEmpty() ? null : normalized);
    }

    public Destination requireById(Long id) {
        Destination destination = id == null ? null : destinationMapper.findById(id);
        if (destination == null) {
            throw BusinessException.notFound("目的地不存在或已下线");
        }
        return destination;
    }
}
