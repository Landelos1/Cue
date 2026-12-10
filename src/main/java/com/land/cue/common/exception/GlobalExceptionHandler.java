package com.land.cue.common.exception;

import com.land.cue.dto.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Objects;

/**
 * 统一处理 Controller 调用链抛出的异常，避免每个接口重复拼装错误响应。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 缺少幂等请求头等必要参数时，返回客户端参数错误。 */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<Result<Void>> handleMissingHeader(MissingRequestHeaderException exception) {
        return ResponseEntity.badRequest().body(Result.fail("缺少请求头：" + exception.getHeaderName()));
    }

    /** 处理业务主动抛出的异常，并使用错误码中定义的 HTTP 状态。 */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(
            BusinessException exception) {

        return ResponseEntity
                .status(exception.getErrorCode().getHttpStatus())
                .body(Result.fail(exception.getMessage()));
    }

    /** 处理请求 DTO 的字段校验失败，返回第一条校验错误信息。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleValidationException(
            MethodArgumentNotValidException exception) {

        String errorMsg = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("请求参数错误");

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Result.fail(errorMsg));
    }

    /** 文件超限时，在进入 Controller 前也能返回统一响应。 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleUploadSize(MaxUploadSizeExceededException exception) {
        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Result.fail("上传内容过大，单张图片不能超过 5MB"));
    }

    /** 上传表单缺少 file 等必要参数时，返回参数错误。 */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Result<Void>> handleMissingFile(MissingServletRequestPartException exception) {
        return ResponseEntity.badRequest()
                .body(Result.fail("缺少上传文件参数：" + exception.getRequestPartName()));
    }

    /** 记录未预期异常的完整日志，对前端只返回通用错误提示。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpectedException(
            Exception exception) {

        log.error("未处理的服务端异常", exception);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.fail("服务器内部错误"));
    }
}
