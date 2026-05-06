package org.example.knowledgehub.model.vo.classroom;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级响应视图对象。
 * 面向前端返回班级基础信息、加入配置、老师信息以及当前用户成员信息。
 */
@Data
public class ClassroomVO implements Serializable {

    /**
     * 班级 ID。
     */
    private Long id;

    /**
     * 班级名称。
     */
    private String name;

    /**
     * 班级码。
     */
    private String code;

    /**
     * 创建班级时返回的明文加入密码，仅创建接口会返回。
     */
    private String joinPassword;

    /**
     * 班级创建老师 ID。
     */
    private Long teacherId;

    /**
     * 班级创建老师展示名称。
     */
    private String teacherName;

    /**
     * 班级创建老师头像。
     */
    private String teacherAvatar;

    /**
     * 班级简介。
     */
    private String description;

    /**
     * 班级封面图 URL。
     */
    private String coverUrl;

    /**
     * 当前正常学生数量。
     */
    private Integer studentCount;

    /**
     * 学生人数上限，null 表示不限制。
     */
    private Integer maxStudentCount;

    /**
     * 是否允许加入：0-不允许，1-允许。
     */
    private Integer joinEnabled;

    /**
     * 加入截止时间。
     */
    private LocalDateTime joinExpireTime;

    /**
     * 班级状态：0-停用，1-正常。
     */
    private Integer status;

    /**
     * 当前用户在班级内的身份：0-学生，1-老师，2-助教。
     */
    private Integer memberRole;

    /**
     * 当前用户成员状态：0-已退出，1-正常，2-被移出，3-待审核。
     */
    private Integer memberStatus;

    /**
     * 当前用户在该班级内的备注。
     */
    private String remark;

    /**
     * 班级创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 班级更新时间。
     */
    private LocalDateTime updateTime;

    private static final long serialVersionUID = 1L;
}
