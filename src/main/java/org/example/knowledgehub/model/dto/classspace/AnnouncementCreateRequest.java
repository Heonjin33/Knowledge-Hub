package org.example.knowledgehub.model.dto.classspace;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 发布班级公告请求。
 * 包含公告所属班级、标题、内容、是否置顶以及可选的发布时间。
 */
@Data
public class AnnouncementCreateRequest implements Serializable {

    /**
     * 班级 ID。
     */
    private Long classId;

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
     * 发布时间；为空时使用当前服务器时间。
     */
    private LocalDateTime publishTime;

    private static final long serialVersionUID = 1L;
}
