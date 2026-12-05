package com.land.cue.common.exception;

import com.land.cue.common.enums.ErrorCode;

/**
 * 可预期的业务异常；携带 ErrorCode，交由 GlobalExceptionHandler 转成统一响应。
 */
public class BusinessException extends RuntimeException {

    /** 业务错误类型，包含对应 HTTP 状态和默认提示。 */
    private final ErrorCode errorCode;

    /** 使用 ErrorCode 中配置的默认提示创建业务异常。 */
    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    /** 使用自定义提示创建业务异常，但保留 ErrorCode 对应的 HTTP 状态。 */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
