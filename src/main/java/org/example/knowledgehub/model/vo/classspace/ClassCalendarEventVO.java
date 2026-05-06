package org.example.knowledgehub.model.vo.classspace;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级日历事件响应对象。
 * 面向前端返回事件时间、类型、创建人和关联业务信息。
 */
@Data
public class ClassCalendarEventVO implements Serializable {

    /**
     * 日历事件 ID。
     */
    private Long id;

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 创建人用户 ID。
     */
    private Long creatorId;

    /**
     * 创建人展示名。
     */
    private String creatorName;

    /**
     * 创建人头像。
     */
    private String creatorAvatar;

    /**
     * 事件标题。
     */
    private String title;

    /**
     * 事件说明。
     */
    private String content;

    /**
     * 事件类型。
     */
    private String eventType;

    /**
     * 事件开始时间。
     */
    private LocalDateTime startTime;

    /**
     * 事件结束时间。
     */
    private LocalDateTime endTime;

    /**
     * 关联业务 ID。
     */
    private Long relatedId;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    private static final long serialVersionUID = 1L;
}
