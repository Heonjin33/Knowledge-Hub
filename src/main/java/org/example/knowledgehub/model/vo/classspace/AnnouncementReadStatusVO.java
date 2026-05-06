package org.example.knowledgehub.model.vo.classspace;

import lombok.Data;
import org.example.knowledgehub.model.vo.classroom.ClassMemberVO;

import java.io.Serializable;
import java.util.List;

/**
 * 公告阅读状态响应对象。
 * 教师查看公告阅读情况时返回已读、未读人数和对应成员列表。
 */
@Data
public class AnnouncementReadStatusVO implements Serializable {

    /**
     * 公告 ID。
     */
    private Long announcementId;

    /**
     * 已读人数。
     */
    private Long readCount;

    /**
     * 未读人数。
     */
    private Long unreadCount;

    /**
     * 已读成员列表。
     */
    private List<ClassMemberVO> readMembers;

    /**
     * 未读成员列表。
     */
    private List<ClassMemberVO> unreadMembers;

    private static final long serialVersionUID = 1L;
}
