package com.resumepro.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一 API 响应封装类
 * <p>
 * 结构：{code, message, data, timestamp}
 * <ul>
 *     <li>code: 0 表示成功，其他为错误码</li>
 *     <li>message: 提示信息</li>
 *     <li>data: 业务数据（泛型）</li>
 *     <li>timestamp: 响应时间戳（毫秒）</li>
 * </ul>
 *
 * @param <T> 业务数据类型
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Result<T> {

    /** 业务状态码：0=成功，其他=错误码 */
    private int code;

    /** 提示信息 */
    private String message;

    /** 业务数据 */
    private T data;

    /** 响应时间戳（毫秒） */
    private long timestamp;

    /**
     * 成功响应（带数据，默认 message="成功"）
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data, System.currentTimeMillis());
    }

    /**
     * 成功响应（带数据和自定义 message）
     */
    public static <T> Result<T> success(T data, String message) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), message, data, System.currentTimeMillis());
    }

    /**
     * 成功响应（无数据）
     */
    public static <T> Result<T> success() {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), null, System.currentTimeMillis());
    }

    /**
     * 失败响应（指定错误码和消息）
     */
    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null, System.currentTimeMillis());
    }

    /**
     * 失败响应（基于 ErrorCode 枚举）
     */
    public static <T> Result<T> error(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getMessage(), null, System.currentTimeMillis());
    }
}
