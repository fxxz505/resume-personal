package com.resumepro.common;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * <p>
 * 统一捕获并处理 Controller 层抛出的异常，转换为标准 {@link Result} 响应。
 * HTTP 状态码根据 {@link ErrorCode} 设置。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(BusinessException ex) {
        log.warn("业务异常: code={}, message={}", ex.getCode(), ex.getMessage());
        ErrorCode errorCode = ex.getErrorCode();
        Result<Void> result;
        if (errorCode != null) {
            result = Result.error(errorCode.getCode(), ex.getMessage());
        } else {
            result = Result.error(ex.getCode(), ex.getMessage());
        }
        HttpStatus httpStatus = HttpStatus.resolve(ex.getHttpStatus());
        return ResponseEntity.status(httpStatus != null ? httpStatus : HttpStatus.INTERNAL_SERVER_ERROR).body(result);
    }

    /**
     * 处理参数校验异常（@RequestBody @Valid）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        // 拼接所有字段错误信息
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败: {}", message);
        Result<Void> result = Result.error(ErrorCode.PARAM_INVALID.getCode(), message);
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus()).body(result);
    }

    /**
     * 处理约束违反异常（@RequestParam @Validated / @PathVariable）
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(cv -> cv.getPropertyPath() + ": " + cv.getMessage())
                .collect(Collectors.joining("; "));
        log.warn("参数约束违反: {}", message);
        Result<Void> result = Result.error(ErrorCode.PARAM_INVALID.getCode(), message);
        return ResponseEntity.status(ErrorCode.PARAM_INVALID.getHttpStatus()).body(result);
    }

    /**
     * 处理访问拒绝异常（Spring Security）
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException ex) {
        log.warn("访问被拒绝: {}", ex.getMessage());
        Result<Void> result = Result.error(ErrorCode.FORBIDDEN);
        return ResponseEntity.status(ErrorCode.FORBIDDEN.getHttpStatus()).body(result);
    }

    /**
     * 兜底处理所有未捕获异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception ex) {
        log.error("系统内部错误", ex);
        Result<Void> result = Result.error(ErrorCode.INTERNAL_ERROR);
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.getHttpStatus()).body(result);
    }
}
