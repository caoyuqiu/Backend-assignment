package com.yunshu.zhixue.common.api;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.function.Function;

/**
 * 统一分页结构，与《04.API接口设计.md》3.6.2 节一致。
 * 页码从 1 开始；{@code total_pages = ceil(total / page_size)}。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    private List<T> items;
    private long page;
    private long pageSize;
    private long total;
    private long totalPages;
    private boolean hasNext;

    public static <T> PageResult<T> empty(long page, long pageSize) {
        return new PageResult<>(List.of(), page, pageSize, 0, 0, false);
    }

    /** 从 MyBatis-Plus 分页对象转换，并映射元素类型。 */
    public static <S, T> PageResult<T> from(IPage<S> source, Function<S, T> mapper) {
        long page = source.getCurrent();
        long pageSize = source.getSize();
        long total = source.getTotal();
        long totalPages = total == 0 ? 0 : (total + pageSize - 1) / pageSize;
        List<T> items = source.getRecords().stream().map(mapper).toList();
        return new PageResult<>(items, page, pageSize, total, totalPages, page < totalPages);
    }
}
