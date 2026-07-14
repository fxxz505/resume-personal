package com.resumepro.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 系统错误码枚举
 * <p>
 * 与前端 ErrorCodes 对应，包含业务错误码、提示信息和 HTTP 状态码。
 * <ul>
 *     <li>0xxx：通用错误</li>
 *     <li>1xxx：客户端错误</li>
 *     <li>2xxx：文件处理错误</li>
 *     <li>3xxx：AI 服务错误</li>
 *     <li>4xxx：模型配置错误</li>
 *     <li>5xxx：系统内部错误</li>
 * </ul>
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Getter
@AllArgsConstructor
public enum ErrorCode {

    /** 成功 */
    SUCCESS(0, "成功", 200),

    /** 参数校验失败 */
    PARAM_INVALID(1001, "参数校验失败", 400),
    /** 未认证 */
    UNAUTHORIZED(1002, "未认证", 401),
    /** 无权限 */
    FORBIDDEN(1003, "无权限", 403),
    /** 资源不存在 */
    NOT_FOUND(1004, "资源不存在", 404),

    /** 文件解析失败 */
    FILE_PARSE_FAILED(2001, "文件解析失败", 422),
    /** 需要 OCR 才能从扫描件提取文字 */
    OCR_REQUIRED(2002, "文件是扫描件或可提取文字过少，需要 OCR 后再导入", 422),
    /** 文件类型或大小不符合要求 */
    FILE_INVALID(2003, "仅支持 10MB 以内的 PDF 或 DOCX 文件", 400),

    /** AI 服务超时 */
    AI_TIMEOUT(3001, "AI服务超时", 504),
    /** AI 服务不可用 */
    AI_UNAVAILABLE(3002, "AI服务不可用", 503),
    /** AI 配额超限 */
    AI_QUOTA_EXCEEDED(3003, "AI配额超限", 429),
    /** API Key 无效 */
    API_KEY_INVALID(3004, "API Key无效", 401),
    /** AI 响应不符合约定格式 */
    AI_RESPONSE_INVALID(3005, "AI响应格式无效", 422),

    /** 模型配置错误 */
    MODEL_CONFIG_ERROR(4001, "模型配置错误", 422),

    /** 系统内部错误 */
    INTERNAL_ERROR(5001, "系统内部错误", 500);

    /** 业务错误码 */
    private final int code;

    /** 错误提示信息 */
    private final String message;

    /** 对应的 HTTP 状态码 */
    private final int httpStatus;
}
