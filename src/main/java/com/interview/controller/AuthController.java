package com.interview.controller;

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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 认证 Controller
 *
 * 【修改原因 v3】2024-07 登录模块修复
 * 1. 注入 PasswordEncoder（BCryptPasswordEncoder）替代 Hutool 静态调用
 * 2. 添加登陆校验全链路日志：DB密文 → 明文密码 → matches结果
 * 3. 完善用户不存在 / 密码错误的分类异常抛出
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    /**
     * 登录
     *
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
        log.info("===== 用户登录请求: username={} =====", req.getUsername());

        // ===== 1. 根据用户名查找用户 =====
        // 【修改 v3】查询前打印明文信息
        log.info("登录查询: 接收明文密码=[{}]", req.getPassword());

        User user = userService.lambdaQuery()
                .eq(User::getUsername, req.getUsername())
                .one();

        if (user == null) {
            log.warn("登录失败 — 用户不存在: {}", req.getUsername());
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // ===== 2. 校验密码（使用 Spring Bean PasswordEncoder） =====
        // 【修改 v3】详细打印密码校验全链路日志，方便定位 1003 密码错误原因
        log.info("数据库查询结果: id={}, username={}, nickname={}", user.getId(), user.getUsername(), user.getNickname());
        log.info("数据库BCrypt密文: [{}]", user.getPassword());
        log.info("前端传入明文  : [{}]", req.getPassword());

        boolean matches = passwordEncoder.matches(req.getPassword(), user.getPassword());
        log.info("BCrypt密码比对: matches={}", matches);

        if (!matches) {
            log.warn("登录失败 — 密码错误: username={}, DBhash=[{}], 明文=[{}]",
                    req.getUsername(), user.getPassword(), req.getPassword());
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }

        // ===== 3. 检查用户状态 =====
        if (user.getStatus() != null && user.getStatus() == 0) {
            log.warn("登录失败 — 账号已被禁用: {}", req.getUsername());
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用");
        }

        // ===== 4. 生成 JWT Token =====
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("username", user.getUsername());
        String token = jwtUtil.generateToken(claims);

        // ===== 5. 构建响应（脱敏：不返回密码） =====
        LoginRespDTO.UserInfo userInfo = new LoginRespDTO.UserInfo();
        userInfo.setId(user.getId());
        userInfo.setUsername(user.getUsername());
        userInfo.setNickname(user.getNickname());
        userInfo.setAvatar(user.getAvatar());
        userInfo.setEmail(user.getEmail());

        LoginRespDTO resp = new LoginRespDTO();
        resp.setToken(token);
        resp.setUserInfo(userInfo);

        log.info("===== 用户登录成功: id={}, username={} =====", user.getId(), user.getUsername());
        return Result.success("登录成功", resp);
    }
}
