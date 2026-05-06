package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级日历事件实体，对应 class_calendar_event 表。
 * 保存教师在班级空间设置的考试、课程、作业等时间事件。
 */
@TableName(value = "class_calendar_event")
@Data
public class ClassCalendarEvent implements Serializable {

    /**
     * 日历事件主键，使用 MyBatis-Plus 雪花算法生成。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 事件所属班级 ID。
     */
    private Long classId;

    /**
     * 创建事件的教师用户 ID。
     */
    private Long creatorId;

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

    /**
     * 逻辑删除字段：0-未删除，1-已删除。
     */
    @TableLogic
    private Integer isDelete;

    /**
     * 记录创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 记录更新时间。
     */
    private LocalDateTime updateTime;

    private static final long serialVersionUID = 1L;
}
