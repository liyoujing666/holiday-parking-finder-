package com.gusu.parking.mapper;

import com.gusu.parking.entity.User;
import org.apache.ibatis.annotations.Param;

public interface UserMapper {
    User findById(@Param("id") Long id);

    User findByUsername(@Param("username") String username);

    int insert(User user);

    long countAll();
}
