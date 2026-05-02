package org.example.knowledgehub.model.vo.classroom;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 通用分页响应对象。
 *
 * @param <T> 当前分页记录类型
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageVO<T> implements Serializable {

    /**
     * 当前页记录列表。
     */
    private List<T> records;

    /**
     * 总记录数。
     */
    private long total;

    /**
     * 每页大小。
     */
    private long size;

    /**
     * 当前页码。
     */
    private long current;

    /**
     * 总页数。
     */
    private long pages;

    private static final long serialVersionUID = 1L;
}
