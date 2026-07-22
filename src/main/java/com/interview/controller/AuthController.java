package com.interview.controller;

import cn.hutool.crypto.digest.BCrypt;
import com.interview.common.exception.BusinessException;
import com.interview.common.result.Result;
import com.interview.common.result.ResultCode;
import com.interview.dto.auth.LoginReqDTO;
import com.interview.dto.auth.LoginRespDTO;
import com.interview.entity.User;
import com.interview.service.UserService;
import com.interview.util.JwtUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 认证 Controller
 * <p>
 * 提供登录、鉴权相关接口
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;

    /**
     * 登录
     * <p>
     * POST /api/auth/login
     * <pre>
     * 请求体：
     * {
     *   "username": "admin",
     *   "password": "123456"
     * }
     *
     * 成功响应：
     * {
     *   "code": 200,
     *   "message": "登录成功",
     *   "data": {
     *     "token": "eyJhbGciOiJIUzI1NiJ9...",
     *     "userInfo": {
     *       "id": 1,
     *       "username": "admin",
     *       "nickname": "管理员",
     *       "avatar": null,
     *       "email": "admin@example.com"
     *     }
     *   }
     * }
     * </pre>
     */
    @PostMapping("/login")
    public Result<LoginRespDTO> login(@Valid @RequestBody LoginReqDTO req) {
        log.info("用户登录请求: username={}", req.getUsername());

        // 1. 根据用户名查找用户
        User user = userService.lambdaQuery()
                .eq(User::getUsername, req.getUsername())
                .one();

        if (user == null) {
            log.warn("登录失败，用户不存在: {}", req.getUsername());
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 2. 校验密码（使用 BCrypt 验密）
        if (!BCrypt.checkpw(req.getPassword(), user.getPassword())) {
            log.warn("登录失败，密码错误: {}", req.getUsername());
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }

        // 3. 检查用户状态
        if (user.getStatus() != null && user.getStatus() == 0) {
            log.warn("登录失败，账号已被禁用: {}", req.getUsername());
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用");
        }

        // 4. 生成 JWT Token
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("username", user.getUsername());
        String token = jwtUtil.generateToken(claims);

        // 5. 构建响应（脱敏：不返回密码）
        LoginRespDTO.UserInfo userInfo = new LoginRespDTO.UserInfo();
        userInfo.setId(user.getId());
        userInfo.setUsername(user.getUsername());
        userInfo.setNickname(user.getNickname());
        userInfo.setAvatar(user.getAvatar());
        userInfo.setEmail(user.getEmail());

        LoginRespDTO resp = new LoginRespDTO();
        resp.setToken(token);
        resp.setUserInfo(userInfo);

        log.info("用户登录成功: id={}, username={}", user.getId(), user.getUsername());
        return Result.success("登录成功", resp);
    }
}
