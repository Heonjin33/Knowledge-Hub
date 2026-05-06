package org.example.knowledgehub.model.dto.classroom;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 创建班级请求。
 */
@Data
public class ClassroomCreateRequest implements Serializable {

    /**
     * 班级名称，必填。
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
     * 学生人数上限，null 表示不限制。
     */
    private Integer maxStudentCount;

    /**
     * 是否允许加入：0-不允许，1-允许。
     */
    private Integer joinEnabled;

    /**
     * 教师自定义的 6 位班级加入密码；为空时后端自动生成 6 位密码。
     */
    private String joinPassword;

    /**
     * 加入截止时间，null 表示长期有效。
     */
    private LocalDateTime joinExpireTime;

    private static final long serialVersionUID = 1L;
}
