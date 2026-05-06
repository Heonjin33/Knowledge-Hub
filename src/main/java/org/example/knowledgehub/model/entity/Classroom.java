package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级信息实体，对应数据库 classroom 表。
 * 保存班级基础信息、加入配置、创建老师以及启停/逻辑删除状态。
 */
@TableName(value = "classroom")
@Data
public class Classroom implements Serializable {

    /**
     * 班级主键，使用 MyBatis-Plus 雪花算法生成。
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 班级名称。
     */
    private String name;

    /**
     * 班级码，学生或老师加入班级时使用，数据库唯一。
     */
    private String code;

    /**
     * 加入密码的 BCrypt 哈希值，不存储明文密码。
     */
    private String joinPasswordHash;

    /**
     * 当前班级加入密码明文，仅用于教师查看和管理，学生加入时仍通过哈希字段校验。
     */
    private String joinPassword;

    /**
     * 班级创建者用户 ID。
     */
    private Long teacherId;

    /**
     * 班级简介。
     */
    private String description;

    /**
     * 班级封面图 URL。
     */
    private String coverUrl;

    /**
     * 当前正常状态的学生数量，不统计老师成员。
     */
    private Integer studentCount;

    /**
     * 班级学生人数上限，null 表示不限制。
     */
    private Integer maxStudentCount;

    /**
     * 是否允许通过班级码加入：0-不允许，1-允许。
     */
    private Integer joinEnabled;

    /**
     * 加入截止时间，null 表示长期有效。
     */
    private LocalDateTime joinExpireTime;

    /**
     * 班级状态：0-停用，1-正常。
     */
    private Integer status;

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
