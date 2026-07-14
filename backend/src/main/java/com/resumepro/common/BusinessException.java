package com.resumepro.common;

import lombok.Getter;

/**
 * 业务异常
 * <p>
 * 用于在业务逻辑中抛出可预期的错误，由 {@link GlobalExceptionHandler} 统一捕获并转换为 {@link Result} 响应。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 错误码枚举 */
    private final ErrorCode errorCode;

    /** HTTP 状态码 */
    private final int httpStatus;

    /**
     * 基于 ErrorCode 构造业务异常
     *
     * @param errorCode 错误码枚举
     */
    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.httpStatus = errorCode.getHttpStatus();
    }

    /**
     * 基于 ErrorCode 和自定义消息构造业务异常
     *
     * @param errorCode 错误码枚举
     * @param message   自定义错误消息
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = errorCode.getHttpStatus();
    }

    /**
     * 基于显式参数构造业务异常
     *
     * @param code       业务错误码
     * @param message    错误消息
     * @param httpStatus HTTP 状态码
     */
    public BusinessException(int code, String message, int httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
        // 无法精确映射到具体枚举，使用 code 反查
        ErrorCode matched = null;
        for (ErrorCode ec : ErrorCode.values()) {
            if (ec.getCode() == code) {
                matched = ec;
                break;
            }
        }
        this.errorCode = matched;
    }

    /**
     * 获取业务错误码（若 errorCode 为 null，则返回 -1）
     *
     * @return 业务错误码
     */
    public int getCode() {
        return errorCode != null ? errorCode.getCode() : -1;
    }
}
