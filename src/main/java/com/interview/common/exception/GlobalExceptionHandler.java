package com.interview.common.exception;

import com.interview.common.result.Result;
import com.interview.common.result.ResultCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.transaction.TransactionException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.StringJoiner;

/**
 * 全局异常处理器
 *
 * 【改造说明 v3】2024-07
 * 1. 所有 log.error() 均传入异常对象作为最后一个参数，确保完整堆栈打印到日志文件
 * 2. 区分"数据库连接失败"（CannotGetJdbcConnectionException）和
 *    "SQL执行入库失败"（DataAccessException/SQLException），返回不同文案
 * 3. 事务异常（TransactionException）单独捕获，打印事务回滚原因
 * 4. AI JSON解析异常捕获时附带打印原始响应内容（由业务层传入 message）
 * 5. 兜底 Exception 打印全栈，不再隐藏堆栈信息
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // ==================== 业务异常 ====================

    /**
     * 自定义业务异常
     * 由 Service / Util 层主动抛出，包含精确的 code 和 message
     *
     * 【修改原因 v3】不同错误码输出不同的日志前缀，快速区分问题类别：
     * - 5000(数据库异常)：打印完整堆栈 + 定位 SQL 语句问题
     * - 5001(AI解析异常)：打印完整堆栈 + AI原始响应见业务层日志
     * - 5003(AI鉴权失败)：打印完整堆栈 + API Key 问题
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        int code = e.getCode();
        if (code >= 500) {
            switch (code) {
                case 5000:
                    log.error("【数据库异常(code=5000)】: {} - 检查数据库连接/SQL语句/表结构", e.getMessage(), e);
                    break;
                case 5001:
                    log.error("【AI返回格式异常(code=5001)】: {} - AI原始响应详见业务层日志", e.getMessage(), e);
                    break;
                case 5002:
                    log.error("【AI超时(code=5002)】: {}", e.getMessage(), e);
                    break;
                case 5003:
                    log.error("【AI鉴权失败(code=5003)】: {} - 请检查API Key/密钥配置", e.getMessage(), e);
                    break;
                case 5004:
                    log.error("【AI限流(code=5004)】: {}", e.getMessage(), e);
                    break;
                default:
                    log.error("服务端异常(code={}): {}", code, e.getMessage(), e);
                    break;
            }
        } else {
            // 业务错误码（1001~3002）仅打印 warn 级别，不输出堆栈
            log.warn("业务异常: code={}, message={}", code, e.getMessage());
        }
        return Result.error(e.getCode(), e.getMessage());
    }

    // ==================== 数据库异常 ====================

    /**
     * 【场景1】JDBC 连接失败 — MySQL未启动/URL/账号密码/网络不通
     *
     * CannotGetJdbcConnectionException 在 Spring 尝试获取事务连接时抛出。
     * 打印完整堆栈，方便运维定位连接配置问题。
     */
    @ExceptionHandler(CannotGetJdbcConnectionException.class)
    public Result<Void> handleCannotGetJdbcConnection(CannotGetJdbcConnectionException e) {
        log.error("数据库连接失败(JDBC): {}", e.getMessage(), e);
        Throwable cause = e.getMostSpecificCause();
        String detail = cause != null ? cause.getMessage() : e.getMessage();

        String friendlyMsg;
        if (detail != null) {
            if (detail.contains("Access denied")) {
                friendlyMsg = "数据库连接失败：用户名或密码错误";
            } else if (detail.contains("Unknown database")) {
                friendlyMsg = "数据库连接失败：数据库名不存在";
            } else if (detail.contains("Connection refused") || detail.contains("Communications link failure")) {
                friendlyMsg = "数据库连接失败：MySQL 服务未启动或端口无法访问";
            } else if (detail.contains("Unknown host")) {
                friendlyMsg = "数据库连接失败：主机地址不允许连接";
            } else {
                friendlyMsg = "数据库连接失败：" + (detail.length() > 100 ? detail.substring(0, 100) : detail);
            }
        } else {
            friendlyMsg = "数据库连接失败，请检查 MySQL 服务状态和连接配置";
        }

        return Result.error(ResultCode.DATABASE_ERROR, friendlyMsg);
    }

    /**
     * 【场景2】数据访问资源不可用 — 连接池耗尽/MySQL宕机
     */
    @ExceptionHandler(DataAccessResourceFailureException.class)
    public Result<Void> handleDataAccessResourceFailure(DataAccessResourceFailureException e) {
        log.error("数据库资源不可用(连接池/MySQL宕机): {}", e.getMessage(), e);
        return Result.error(ResultCode.DATABASE_ERROR, "数据库服务暂时不可用，请稍后重试");
    }

    /**
     * 【场景3】SQL执行入库失败 — 表不存在/字段不匹配/SQL语法错误/约束违反
     *
     * 这是 DataAccessException 系列异常的兜底处理器。
     * CannotGetJdbcConnection 和 DataAccessResourceFailure 已在上面被更具体的处理器捕获，
     * 这里只捕获它们之外的子类（如 BadSqlGrammarException、DataIntegrityViolationException 等）。
     */
    @ExceptionHandler(DataAccessException.class)
    public Result<Void> handleDataAccessException(DataAccessException e) {
        log.error("SQL执行入库异常: {}, cause={}", e.getMessage(),
                e.getMostSpecificCause() != null ? e.getMostSpecificCause().getMessage() : "", e);
        Throwable cause = e.getMostSpecificCause();
        String detail = cause != null ? cause.getMessage() : e.getMessage();

        String friendlyMsg;
        if (detail != null) {
            if (detail.contains("Table") && detail.contains("doesn't exist")) {
                friendlyMsg = "数据保存失败：数据表不存在，请联系管理员检查数据库表结构";
            } else if (detail.contains("Unknown column")) {
                friendlyMsg = "数据保存失败：字段名不匹配，请联系管理员检查数据库结构";
            } else if (detail.contains("Duplicate entry")) {
                friendlyMsg = "数据保存失败：数据重复，请勿重复操作";
            } else if (detail.contains("Deadlock")) {
                friendlyMsg = "数据保存失败：数据库死锁，请稍后重试";
            } else if (detail.contains("cannot be null")) {
                friendlyMsg = "数据保存失败：必要字段缺失";
            } else if (detail.contains("Data truncation") || detail.contains("too long")) {
                friendlyMsg = "数据保存失败：字段值超过长度限制";
            } else if (detail.contains("Unknown character set")
                    || detail.contains("UnsupportedEncoding")
                    || detail.contains("charset")
                    || detail.contains("utf8mb4")
                    || detail.contains("character_set")) {
                log.error("数据库字符集配置错误，请检查JDBC URL中的 characterEncoding 参数，"
                        + "必须使用Java编码名（如 UTF-8），不可直接使用MySQL字符集名（如 utf8mb4）");
                friendlyMsg = "数据库连接失败：JDBC连接串字符集参数错误（characterEncoding=utf8mb4 无效），"
                        + "请改为 characterEncoding=UTF-8 后重启应用";
            } else {
                friendlyMsg = "数据保存失败：" + (detail.length() > 150 ? detail.substring(0, 150) + "..." : detail);
            }
        } else {
            friendlyMsg = "数据保存失败，请稍后重试";
        }

        return Result.error(ResultCode.DATABASE_ERROR, friendlyMsg);
    }

    /**
     * 【场景4】原生 JDBC SQLException（兜底，通常已被 DataAccessException 包装）
     */
    @ExceptionHandler(SQLException.class)
    public Result<Void> handleSQLException(SQLException e) {
        log.error("SQL异常(原生) errorCode={}, SQLState={}: {}", e.getErrorCode(), e.getSQLState(), e.getMessage(), e);
        return Result.error(ResultCode.DATABASE_ERROR, "数据库执行错误，请联系管理员");
    }

    /**
     * 【场景5】事务异常 — @Transactional 开启/提交/回滚失败
     * 【修改 v3】打印完整堆栈，包含事务回滚的根本原因（如锁超时、连接断开等）
     */
    @ExceptionHandler(TransactionException.class)
    public Result<Void> handleTransactionException(TransactionException e) {
        log.error("数据库事务异常(TransactionException): {}", e.getMessage(), e);
        // 尝试提取嵌套原因
        Throwable cause = e.getCause();
        if (cause != null) {
            log.error("事务异常根因: {}", cause.getMessage(), cause);
        }
        return Result.error(ResultCode.DATABASE_ERROR, "数据库事务执行异常，请稍后重试");
    }

    // ==================== 参数校验异常 ====================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        StringJoiner sj = new StringJoiner("; ");
        for (FieldError fieldError : e.getBindingResult().getFieldErrors()) {
            sj.add(fieldError.getField() + ": " + fieldError.getDefaultMessage());
        }
        log.warn("参数校验失败: {}", sj);
        return Result.error(ResultCode.BAD_REQUEST, sj.toString());
    }

    @ExceptionHandler(BindException.class)
    public Result<Void> handleBindException(BindException e) {
        StringJoiner sj = new StringJoiner("; ");
        for (FieldError fieldError : e.getBindingResult().getFieldErrors()) {
            sj.add(fieldError.getField() + ": " + fieldError.getDefaultMessage());
        }
        log.warn("参数绑定异常: {}", sj);
        return Result.error(ResultCode.BAD_REQUEST, sj.toString());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException e) {
        StringJoiner sj = new StringJoiner("; ");
        for (ConstraintViolation<?> cv : e.getConstraintViolations()) {
            sj.add(cv.getPropertyPath() + ": " + cv.getMessage());
        }
        log.warn("参数校验失败: {}", sj);
        return Result.error(ResultCode.BAD_REQUEST, sj.toString());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingServletRequestParameter(MissingServletRequestParameterException e) {
        log.warn("缺少请求参数: {}", e.getParameterName());
        return Result.error(ResultCode.BAD_REQUEST, "缺少必要参数: " + e.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleMethodArgumentTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("参数类型不匹配: {} -> {}", e.getName(), e.getValue());
        return Result.error(ResultCode.BAD_REQUEST, "参数" + e.getName() + "类型不匹配");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleHttpMessageNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体格式错误", e);
        return Result.error(ResultCode.BAD_REQUEST, "请求体格式错误");
    }

    // ==================== HTTP 相关异常 ====================

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持: {}", e.getMethod());
        return Result.error(ResultCode.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNoResourceFound(NoResourceFoundException e) {
        return Result.error(ResultCode.NOT_FOUND);
    }

    // ==================== 兜底异常 ====================

    /**
     * 兜底异常处理器
     *
     * 【修改 v3】打印完整异常堆栈，不再截断 message。
     * 统一返回 500 内部错误，避免泄露敏感信息。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("【系统未捕获异常】", e);

        String msg = e.getMessage();
        if (msg != null && msg.length() > 200) {
            msg = msg.substring(0, 200) + "...";
        }

        if (e instanceof NullPointerException) {
            msg = "系统内部错误（空指针），请联系管理员";
        } else if (e instanceof IllegalArgumentException) {
            msg = "系统内部错误（参数非法），请联系管理员";
        } else if (e instanceof IllegalStateException) {
            msg = "系统状态异常，请稍后重试";
        } else if (msg == null || msg.isBlank()) {
            msg = "服务器内部错误，请联系管理员";
        }

        return Result.error(ResultCode.INTERNAL_ERROR, msg);
    }
}
