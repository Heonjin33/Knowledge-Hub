package org.example.knowledgehub.model.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


/**
 * 为AI总结的会话标题进行封装
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TitleResult {

    /**
     * AI 返回的标题
     */
    private String title;

    /**
     * 统计 token 用量
     */
    private Long tokenUsage;
}
