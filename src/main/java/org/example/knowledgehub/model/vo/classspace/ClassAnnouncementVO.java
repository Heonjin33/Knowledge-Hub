package org.example.knowledgehub.model.vo.classspace;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级公告响应对象。
 * 返回公告内容、发布人、置顶状态、阅读统计和当前用户已读状态。
 */
@Data
public class ClassAnnouncementVO implements Serializable {

    /**
     * 公告 ID。
     */
    private Long id;

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 发布人用户 ID。
     */
    private Long publisherId;

    /**
     * 发布人展示名。
     */
    private String publisherName;

    /**
     * 发布人头像。
     */
    private String publisherAvatar;

    /**
     * 公告标题。
     */
    private String title;

    /**
     * 公告内容。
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
     * 当前登录用户是否已读。
     */
    private Boolean read;

    /**
     * 已读人数。
     */
    private Long readCount;

    /**
     * 未读人数。
     */
    private Long unreadCount;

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
