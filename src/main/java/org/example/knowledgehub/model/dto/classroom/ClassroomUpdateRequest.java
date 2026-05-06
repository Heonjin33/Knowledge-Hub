package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 修改班级信息请求。
 */
@Data
public class ClassroomUpdateRequest implements Serializable {

    /**
     * 班级 ID，必填。
     */
    private Long classId;

    /**
     * 班级名称。
     */
    private String name;

    /**
     * 班级简介。
     */
    private String description;

    /**
     * 班级封面图 URL。
     */
    private String coverUrl;

    /**
     * 学生人数上限，null 表示不更新。
     */
    private Integer maxStudentCount;

    /**
     * 是否允许加入：0-不允许，1-允许。
     */
    private Integer joinEnabled;

    /**
     * 教师更新后的 6 位班级加入密码；为空或未传时不修改当前密码。
     */
    private String joinPassword;

    /**
     * 加入截止时间。
     */
    private LocalDateTime joinExpireTime;

    /**
     * 是否更新加入截止时间。为 true 时，即使 joinExpireTime 为 null 也会清空原截止时间。
     */
    private Boolean updateJoinExpireTime;

    private static final long serialVersionUID = 1L;
}
