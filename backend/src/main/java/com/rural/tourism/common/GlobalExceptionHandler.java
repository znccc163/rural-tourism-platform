package com.rural.tourism.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import java.util.Set;

/**
 * 全局异常统一处理器：规范 SLF4J 日志记录、附带 traceId 并对内部异常脱敏
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException ex) {
        log.warn("业务异常 [traceId={}]: code={}, message={}", currentTraceId(), ex.getCode(), ex.getMessage());
        return Result.fail(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        String msg = fieldError != null ? fieldError.getDefaultMessage() : "请求参数校验失败";
        log.warn("参数校验失败 [traceId={}]: {}", currentTraceId(), msg);
        return Result.fail(400, msg);
    }

    @ExceptionHandler(BindException.class)
    public Result<Void> handleBind(BindException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        String msg = fieldError != null ? fieldError.getDefaultMessage() : "请求参数绑定失败";
        log.warn("参数绑定失败 [traceId={}]: {}", currentTraceId(), msg);
        return Result.fail(400, msg);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException ex) {
        Set<ConstraintViolation<?>> violations = ex.getConstraintViolations();
        String msg = violations.isEmpty() ? "请求参数不合法" : violations.iterator().next().getMessage();
        log.warn("约束校验失败 [traceId={}]: {}", currentTraceId(), msg);
        return Result.fail(400, msg);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class
    })
    public Result<Void> handleBadRequest(Exception ex) {
        log.warn("非法请求格式 [traceId={}]: {}", currentTraceId(), ex.getMessage());
        return Result.fail(400, "请求参数格式不正确或缺少必填参数");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        log.warn("不支持的请求方法 [traceId={}]: {}", currentTraceId(), ex.getMessage());
        return Result.fail(405, "不支持的 HTTP 请求方法");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        log.warn("上传文件超过大小限制 [traceId={}]", currentTraceId());
        return Result.fail(400, "上传文件大小超出限制，单张图片最大支持 5MB");
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception ex) {
        String traceId = currentTraceId();
        // 仅在服务端记录完整异常栈，禁止向前端暴露内部结构/SQL 信息
        log.error("系统内部未捕获异常 [traceId={}]", traceId, ex);
        String msg = traceId != null
                ? "系统繁忙，请稍后重试（追踪码：" + traceId + "）"
                : "系统繁忙，请稍后重试";
        return Result.fail(500, msg);
    }

    private String currentTraceId() {
        return MDC.get("traceId");
    }
}
