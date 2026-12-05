package com.land.cue.common;

public class Result<T> {

    private final boolean success;
    private final String errorMsg;
    private final T data;
    private final Long total;

    private Result(boolean success, String errorMsg, T data, Long total) {
        this.success = success;
        this.errorMsg = errorMsg;
        this.data = data;
        this.total = total;
    }

    public static Result<Void> ok() {
        return new Result<>(true, null, null, null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(true, null, data, null);
    }

    public static <T> Result<T> ok(T data, long total) {
        return new Result<>(true, null, data, total);
    }

    public static Result<Void> fail(String errorMsg) {
        return new Result<>(false, errorMsg, null, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getErrorMsg() {
        return errorMsg;
    }

    public T getData() {
        return data;
    }

    public Long getTotal() {
        return total;
    }
}