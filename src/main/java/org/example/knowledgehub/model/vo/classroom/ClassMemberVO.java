package org.example.knowledgehub.model.vo.classroom;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级成员响应视图对象。
 * 用于老师查看学生列表时返回成员关系和用户基础信息。
 */
@Data
public class ClassMemberVO implements Serializable {

    /**
     * 成员记录 ID。
     */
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
     * 用户账号。
     */
    private String account;

    /**
     * 用户昵称。
     */
    private String nickname;

    /**
     * 用户头像 URL。
     */
    private String avatar;

    /**
     * 用户系统角色，例如 user、teacher、admin。
     */
    private String userRole;

    /**
     * 班级内身份：0-学生，1-老师，2-助教。
     */
    private Integer memberRole;

    /**
     * 成员状态：0-已退出，1-正常，2-被移出，3-待审核。
     */
    private Integer status;

    /**
     * 成员备注。
     */
    private String remark;

    /**
     * 加入时间。
     */
    private LocalDateTime joinTime;

    /**
     * 离开时间。
     */
    private LocalDateTime leaveTime;

    private static final long serialVersionUID = 1L;
}
