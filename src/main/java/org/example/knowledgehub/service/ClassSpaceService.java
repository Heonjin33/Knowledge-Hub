package org.example.knowledgehub.service;

import org.example.knowledgehub.model.dto.classspace.AnnouncementCreateRequest;
import org.example.knowledgehub.model.dto.classspace.AnnouncementUpdateRequest;
import org.example.knowledgehub.model.dto.classspace.CalendarEventSaveRequest;
import org.example.knowledgehub.model.entity.ClassSharedFile;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.ClassMemberVO;
import org.example.knowledgehub.model.vo.classspace.AnnouncementReadStatusVO;
import org.example.knowledgehub.model.vo.classspace.ClassAnnouncementVO;
import org.example.knowledgehub.model.vo.classspace.ClassCalendarEventVO;
import org.example.knowledgehub.model.vo.classspace.ClassSharedFileVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 班级空间业务服务接口。
 * 承载班级详情页中的成员、公告、共享文件和日历事件能力。
 */
public interface ClassSpaceService {

    /**
     * 查询班级空间成员列表，所有班级正常成员可查看。
     *
     * @param classId   班级 ID
     * @param loginUser 当前登录用户
     * @return 班级成员列表
     */
    List<ClassMemberVO> listMembers(Long classId, User loginUser);

    /**
     * 上传班级共享文件，仅教师可操作。
     *
     * @param classId     班级 ID
     * @param file        上传文件
     * @param description 文件说明
     * @param loginUser   当前登录用户
     * @return 上传后的共享文件信息
     */
    ClassSharedFileVO uploadFile(Long classId, MultipartFile file, String description, User loginUser);

    /**
     * 查询班级共享文件列表，所有班级正常成员可查看。
     *
     * @param classId   班级 ID
     * @param loginUser 当前登录用户
     * @return 共享文件列表
     */
    List<ClassSharedFileVO> listFiles(Long classId, User loginUser);

    /**
     * 获取可下载的共享文件实体，所有班级正常成员可下载。
     *
     * @param fileId    共享文件 ID
     * @param loginUser 当前登录用户
     * @return 共享文件实体
     */
    ClassSharedFile getDownloadFile(Long fileId, User loginUser);

    /**
     * 删除班级共享文件，仅教师可操作。
     *
     * @param fileId    共享文件 ID
     * @param loginUser 当前登录用户
     * @return 是否删除成功
     */
    Boolean deleteFile(Long fileId, User loginUser);

    /**
     * 发布班级公告，仅教师和助教可操作。
     *
     * @param request   发布公告请求
     * @param loginUser 当前登录用户
     * @return 发布后的公告信息
     */
    ClassAnnouncementVO createAnnouncement(AnnouncementCreateRequest request, User loginUser);

    /**
     * 查询班级公告列表，所有班级正常成员可查看。
     *
     * @param classId   班级 ID
     * @param loginUser 当前登录用户
     * @return 公告列表
     */
    List<ClassAnnouncementVO> listAnnouncements(Long classId, User loginUser);

    /**
     * 标记公告为已读，所有班级正常成员可操作。
     *
     * @param announcementId 公告 ID
     * @param loginUser      当前登录用户
     * @return 是否标记成功
     */
    Boolean markAnnouncementRead(Long announcementId, User loginUser);

    /**
     * 查看公告阅读状态，仅教师可操作。
     *
     * @param announcementId 公告 ID
     * @param loginUser      当前登录用户
     * @return 公告已读和未读成员统计
     */
    AnnouncementReadStatusVO getAnnouncementReadStatus(Long announcementId, User loginUser);

    /**
     * 编辑班级公告，只有公告发布人可以操作。
     *
     * @param request   编辑公告请求
     * @param loginUser 当前登录用户
     * @return 编辑后的公告信息
     */
    ClassAnnouncementVO updateAnnouncement(AnnouncementUpdateRequest request, User loginUser);

    /**
     * 撤回班级公告，只有公告发布人可以操作。
     *
     * @param announcementId 公告 ID
     * @param loginUser      当前登录用户
     * @return 是否撤回成功
     */
    Boolean withdrawAnnouncement(Long announcementId, User loginUser);

    /**
     * 删除班级公告，发布人可删除自己的公告，教师可删除助教发布的公告。
     *
     * @param announcementId 公告 ID
     * @param loginUser      当前登录用户
     * @return 是否删除成功
     */
    Boolean deleteAnnouncement(Long announcementId, User loginUser);

    /**
     * 保存班级日历事件，仅教师可操作。
     *
     * @param request   日历事件保存请求
     * @param loginUser 当前登录用户
     * @return 保存后的日历事件信息
     */
    ClassCalendarEventVO saveCalendarEvent(CalendarEventSaveRequest request, User loginUser);

    /**
     * 查询班级日历事件列表，所有班级正常成员可查看。
     *
     * @param classId   班级 ID
     * @param loginUser 当前登录用户
     * @return 日历事件列表
     */
    List<ClassCalendarEventVO> listCalendarEvents(Long classId, User loginUser);

    /**
     * 删除班级日历事件，仅教师可操作。
     *
     * @param eventId   日历事件 ID
     * @param loginUser 当前登录用户
     * @return 是否删除成功
     */
    Boolean deleteCalendarEvent(Long eventId, User loginUser);
}
