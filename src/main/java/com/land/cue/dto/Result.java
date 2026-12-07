package com.land.cue.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一接口响应对象，对应前端约定的 success、errorMsg、data、total 字段。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result<T> {

    private Boolean success; // 请求是否成功
    private String errorMsg; // 失败时返回的提示信息
    private T data; // 接口实际返回的数据
    private Long total; // 列表总数；非列表响应时为空

    /** 返回成功结果，不携带 data。 */
    public static Result<Void> ok() {
        return new Result<>(true, null, null, null);
    }

    /** 返回成功结果，并携带业务数据。 */
    public static <T> Result<T> ok(T data) {
        return new Result<>(true, null, data, null);
    }

    /** 返回成功的列表结果，同时携带记录总数。 */
    public static <T> Result<T> ok(T data, long total) {
        return new Result<>(true, null, data, total);
    }

    /** 返回失败结果和提示信息。 */
    public static <T> Result<T> fail(String errorMsg) {
        return new Result<>(false, errorMsg, null, null);
    }
}
