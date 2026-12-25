package com.gusu.parking.service;

import com.gusu.parking.common.BusinessException;
import com.gusu.parking.dto.AuthResponse;
import com.gusu.parking.dto.LoginRequest;
import com.gusu.parking.dto.RegisterRequest;
import com.gusu.parking.dto.UserVO;
import com.gusu.parking.entity.User;
import com.gusu.parking.mapper.UserMapper;
import com.gusu.parking.security.AuthUser;
import com.gusu.parking.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.getUsername().trim();
        if (userMapper.findByUsername(username) != null) {
            throw BusinessException.conflict("该用户名已被注册，请更换一个");
        }
        User user = new User();
        user.setUsername(username);
        user.setNickname(request.getNickname().trim());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole("USER");
        user.setStatus(1);
        userMapper.insert(user);
        User saved = userMapper.findById(user.getId());
        return AuthResponse.bearer(jwtService.generateToken(saved), jwtService.expiresInSeconds(), UserVO.from(saved));
    }

    public AuthResponse login(LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername().trim());
        // 不区分“用户名不存在”和“密码错误”，避免账号枚举。
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw BusinessException.unauthorized("用户名或密码不正确");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw BusinessException.forbidden("该账号已停用，请联系管理员");
        }
        return AuthResponse.bearer(jwtService.generateToken(user), jwtService.expiresInSeconds(), UserVO.from(user));
    }

    public UserVO currentUser(AuthUser authUser) {
        User user = userMapper.findById(authUser.id());
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            throw BusinessException.unauthorized("账号不存在或已停用，请重新登录");
        }
        return UserVO.from(user);
    }
}
