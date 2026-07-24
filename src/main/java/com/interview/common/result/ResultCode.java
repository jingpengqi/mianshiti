package com.interview.common.result;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 全局状态码枚举
 *
 * 【错误码规范】
 * - 5000：数据库异常
 * - 5001：AI 接口调用失败（网络错误、解析失败）
 * - 5002：AI 接口超时
 * - 5003：AI 接口认证失败（密钥无效）
 * - 5004：AI 接口请求超频
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    // ==================== 成功 ====================
    SUCCESS(200, "操作成功"),

    // ==================== 客户端错误 ====================
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或Token已过期"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "请求资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方式不支持"),

    // ==================== 业务错误 ====================
    USERNAME_EXISTS(1001, "用户名已存在"),
    USER_NOT_FOUND(1002, "用户不存在"),
    PASSWORD_ERROR(1003, "密码错误"),
    QUESTION_NOT_FOUND(2001, "试题不存在"),
    FAVORITE_ALREADY_EXISTS(3001, "已收藏该试题"),
    FAVORITE_NOT_FOUND(3002, "收藏记录不存在"),

    // ==================== 服务端错误 ====================
    INTERNAL_ERROR(500, "服务器内部错误"),
    DATABASE_ERROR(5000, "数据库连接失败"),
    AI_API_ERROR(5001, "AI接口调用失败"),
    AI_API_TIMEOUT(5002, "AI接口超时"),
    AI_API_AUTH_ERROR(5003, "AI接口认证失败"),
    AI_API_RATE_LIMIT(5004, "AI接口请求超频"),
    SERVICE_UNAVAILABLE(503, "服务暂不可用");

    private final int code;
    private final String message;
}
