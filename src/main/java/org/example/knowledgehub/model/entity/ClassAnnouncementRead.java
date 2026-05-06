package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级公告阅读记录实体，对应 class_announcement_read 表。
 * 用于记录班级成员是否已读某条公告以及首次阅读时间。
 */
@TableName(value = "class_announcement_read")
@Data
public class ClassAnnouncementRead implements Serializable {

    /**
     * 阅读记录主键，使用 MyBatis-Plus 雪花算法生成。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 公告 ID。
     */
    private Long announcementId;

    /**
     * 公告所属班级 ID，冗余保存便于按班级查询。
     */
    private Long classId;

    /**
     * 已读用户 ID。
     */
    private Long userId;

    /**
     * 首次阅读时间。
     */
    private LocalDateTime readTime;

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
