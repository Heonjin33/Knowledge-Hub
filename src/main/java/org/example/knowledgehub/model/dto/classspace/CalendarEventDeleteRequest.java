package org.example.knowledgehub.model.dto.classspace;

import lombok.Data;

import java.io.Serializable;

/**
 * 删除班级日历事件请求。
 * 教师可以根据事件 ID 删除自己班级内的日历事件。
 */
@Data
public class CalendarEventDeleteRequest implements Serializable {

    /**
     * 日历事件 ID。
     */
    private Long eventId;

    private static final long serialVersionUID = 1L;
}
