package org.example.knowledgehub.model.dto.classspace;

import lombok.Data;

import java.io.Serializable;

/**
 * 公告 ID 请求。
 * 用于公告已读、撤回、删除、阅读状态查询等按公告操作的接口。
 */
@Data
public class AnnouncementIdRequest implements Serializable {

    /**
     * 公告 ID。
     */
    private Long announcementId;

    private static final long serialVersionUID = 1L;
}
