package com.land.cue.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/** Feed 的滚动分页结果：下一页原样传回 minTime 和 offset。 */
@Data
@AllArgsConstructor
public class ScrollResult<T> {
    private List<T> list;
    private Long minTime; // 本页读到的最小时间戳，下一页的 max
    private Integer offset; // 已读取多少条与 minTime 相同的记录
    private Boolean hasMore; // 是否还可以继续加载
}
