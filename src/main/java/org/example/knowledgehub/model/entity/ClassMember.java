package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级成员实体，对应数据库 class_member 表。
 * 记录用户在某个班级中的身份、状态、加入/退出时间以及备注信息。
 */
@TableName(value = "class_member")
@Data
public class ClassMember implements Serializable {

    /**
     * 成员记录主键，使用 MyBatis-Plus 雪花算法生成。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 班级内身份：0-学生，1-老师，2-助教。
     */
    private Integer memberRole;

    /**
     * 成员状态：0-已退出，1-正常，2-被移出，3-待审核。
     */
    private Integer status;

    /**
     * 加入时间。
     */
    private LocalDateTime joinTime;

    /**
     * 退出或被移出时间。
     */
    private LocalDateTime leaveTime;

    /**
     * 最近一次管理操作人 ID，例如移除学生或设置助教的老师 ID。
     */
    private Long operatorId;

    /**
     * 成员备注。老师可给学生备注，成员也可维护自己的备注。
     */
    private String remark;

    /**
     * 逻辑删除字段：0-未删除，1-已删除。
     */
    @TableLogic
    private Integer isDelete;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    private LocalDateTime updateTime;

    private static final long serialVersionUID = 1L;
}
