package org.example.knowledgehub.model.dto.classspace;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 编辑班级公告请求。
 * 只有公告发布人可以编辑公告标题、内容、置顶状态和发布时间。
 */
@Data
public class AnnouncementUpdateRequest implements Serializable {

    /**
     * 公告 ID。
     */
    private Long announcementId;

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
     * 发布时间；为空时保留原发布时间。
     */
    private LocalDateTime publishTime;

    private static final long serialVersionUID = 1L;
}
