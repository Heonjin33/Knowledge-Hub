package org.example.knowledgehub.model.dto.classspace;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 保存班级日历事件请求。
 * eventId 为空时创建事件，不为空时更新已有事件。
 */
@Data
public class CalendarEventSaveRequest implements Serializable {

    /**
     * 日历事件 ID，创建时为空。
     */
    private Long eventId;

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 事件标题。
     */
    private String title;

    /**
     * 事件说明。
     */
    private String content;

    /**
     * 事件类型，如 exam、course、homework、other。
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
     * 关联业务 ID，预留给后续考试等模块使用。
     */
    private Long relatedId;

    private static final long serialVersionUID = 1L;
}
