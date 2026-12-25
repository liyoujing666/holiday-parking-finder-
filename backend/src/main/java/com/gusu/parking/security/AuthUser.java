package com.gusu.parking.security;

/** 通过 JWT 解析并回查数据库后放入 SecurityContext 的当前登录用户。 */
public record AuthUser(Long id, String username, String nickname, String role) {
}
