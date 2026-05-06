package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级公告实体，对应 class_announcement 表。
 * 保存公告标题、内容、置顶状态、发布时间、发布人以及撤回状态。
 */
@TableName(value = "class_announcement")
@Data
public class ClassAnnouncement implements Serializable {

    /**
     * 公告主键，使用 MyBatis-Plus 雪花算法生成。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 公告所属班级 ID。
     */
    private Long classId;

    /**
     * 公告发布人用户 ID。
     */
    private Long publisherId;

    /**
     * 公告标题。
     */
    private String title;

    /**
     * 公告正文内容。
     */
    private String content;

    /**
     * 是否置顶：0-否，1-是。
     */
    private Integer pinned;

    /**
     * 公告发布时间。
     */
    private LocalDateTime publishTime;

    /**
     * 公告状态：0-已撤回，1-已发布。
     */
    private Integer status;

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
