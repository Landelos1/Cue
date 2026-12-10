package com.land.cue.common.enums;

import org.springframework.http.HttpStatus;

/**
 * 常见业务错误码及其 HTTP 状态，用于让异常处理器统一生成接口响应。
 */
public enum ErrorCode {

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "请求参数错误"), // 请求格式或参数不合法
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "请先登录"), // 未登录或登录凭证无效
    FORBIDDEN(HttpStatus.FORBIDDEN, "无权访问"), // 已登录但没有操作权限
    NOT_FOUND(HttpStatus.NOT_FOUND, "请求资源不存在"), // 查询的业务数据不存在
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "演出不存在"), // 查询的演出不存在
    CONFLICT(HttpStatus.CONFLICT, "请求与当前资源状态冲突"), // 库存、重复操作等业务冲突
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁"), // 查询超过频率限制
    UPLOAD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "图片上传失败，请稍后重试"); // 文件读取或 OSS 上传失败


    private final HttpStatus httpStatus;
    private final String message;

    ErrorCode(HttpStatus httpStatus, String message) {
        this.httpStatus = httpStatus;
        this.message = message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getMessage() {
        return message;
    }
}
