package org.example.knowledgehub.controller;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.classspace.AnnouncementCreateRequest;
import org.example.knowledgehub.model.dto.classspace.AnnouncementIdRequest;
import org.example.knowledgehub.model.dto.classspace.AnnouncementUpdateRequest;
import org.example.knowledgehub.model.dto.classspace.CalendarEventDeleteRequest;
import org.example.knowledgehub.model.dto.classspace.CalendarEventSaveRequest;
import org.example.knowledgehub.model.dto.classspace.ClassFileDeleteRequest;
import org.example.knowledgehub.model.entity.ClassSharedFile;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.ClassMemberVO;
import org.example.knowledgehub.model.vo.classspace.AnnouncementReadStatusVO;
import org.example.knowledgehub.model.vo.classspace.ClassAnnouncementVO;
import org.example.knowledgehub.model.vo.classspace.ClassCalendarEventVO;
import org.example.knowledgehub.model.vo.classspace.ClassSharedFileVO;
import org.example.knowledgehub.service.ClassSpaceService;
import org.example.knowledgehub.service.UserService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * 班级空间接口控制器。
 * 提供班级详情页使用的成员、公告、共享文件和日历事件接口。
 */
@RestController
@RequestMapping("/classroom/space")
public class ClassSpaceController {

    @Resource
    private ClassSpaceService classSpaceService;

    @Resource
    private UserService userService;

    /**
     * 查询班级成员列表。
     *
     * @param classId 班级 ID
     * @param request HTTP 请求，用于获取当前登录用户
     * @return 班级成员列表
     */
    @GetMapping("/{classId}/members")
    public BaseResponse<List<ClassMemberVO>> listMembers(@PathVariable Long classId,
                                                         HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.listMembers(classId, loginUser));
    }

    /**
     * 上传班级共享文件，仅教师可操作。
     *
     * @param classId     班级 ID
     * @param file        上传文件
     * @param description 文件说明
     * @param request     HTTP 请求，用于获取当前登录用户
     * @return 上传后的共享文件信息
     */
    @PostMapping("/files/upload")
    public BaseResponse<ClassSharedFileVO> uploadFile(@RequestParam Long classId,
                                                      @RequestParam MultipartFile file,
                                                      @RequestParam(required = false) String description,
                                                      HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.uploadFile(classId, file, description, loginUser));
    }

    /**
     * 查询班级共享文件列表。
     *
     * @param classId 班级 ID
     * @param request HTTP 请求，用于获取当前登录用户
     * @return 共享文件列表
     */
    @GetMapping("/{classId}/files")
    public BaseResponse<List<ClassSharedFileVO>> listFiles(@PathVariable Long classId,
                                                           HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.listFiles(classId, loginUser));
    }

    /**
     * 下载班级共享文件，所有班级成员可操作。
     *
     * @param fileId  共享文件 ID
     * @param request HTTP 请求，用于获取当前登录用户
     * @return 文件二进制响应
     */
    @GetMapping("/files/{fileId}/download")
    public ResponseEntity<org.springframework.core.io.Resource> downloadFile(@PathVariable Long fileId,
                                                                             HttpServletRequest request) {
        return buildFileResponse(fileId, request, "attachment");
    }

    /**
     * 预览班级共享文件，所有班级成员可操作。
     *
     * @param fileId  共享文件 ID
     * @param request HTTP 请求，用于获取当前登录用户
     * @return 文件二进制响应
     */
    @GetMapping("/files/{fileId}/preview")
    public ResponseEntity<org.springframework.core.io.Resource> previewFile(@PathVariable Long fileId,
                                                                            HttpServletRequest request) {
        return buildFileResponse(fileId, request, "inline");
    }

    private ResponseEntity<org.springframework.core.io.Resource> buildFileResponse(Long fileId,
                                                                                   HttpServletRequest request,
                                                                                   String disposition) {
        User loginUser = userService.getLoginUser(request);
        ClassSharedFile file = classSpaceService.getDownloadFile(fileId, loginUser);
        FileSystemResource resource = new FileSystemResource(Path.of(file.getFilePath()));
        String encodedName = URLEncoder.encode(file.getOriginalName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        String contentType = file.getContentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM_VALUE
                : file.getContentType();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        disposition + "; filename*=UTF-8''" + encodedName)
                .body(resource);
    }

    /**
     * 删除班级共享文件，仅教师可操作。
     *
     * @param deleteRequest 删除文件请求
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 是否删除成功
     */
    @PostMapping("/files/delete")
    public BaseResponse<Boolean> deleteFile(@RequestBody ClassFileDeleteRequest deleteRequest,
                                            HttpServletRequest request) {
        ThrowUtils.throwIf(deleteRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.deleteFile(deleteRequest.getFileId(), loginUser));
    }

    /**
     * 发布班级公告，仅教师和助教可操作。
     *
     * @param createRequest 发布公告请求
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 发布后的公告信息
     */
    @PostMapping("/announcements/create")
    public BaseResponse<ClassAnnouncementVO> createAnnouncement(@RequestBody AnnouncementCreateRequest createRequest,
                                                                HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.createAnnouncement(createRequest, loginUser));
    }

    /**
     * 查询班级公告列表。
     *
     * @param classId 班级 ID
     * @param request HTTP 请求，用于获取当前登录用户
     * @return 公告列表
     */
    @GetMapping("/{classId}/announcements")
    public BaseResponse<List<ClassAnnouncementVO>> listAnnouncements(@PathVariable Long classId,
                                                                     HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.listAnnouncements(classId, loginUser));
    }

    /**
     * 标记公告为已读。
     *
     * @param idRequest 公告 ID 请求
     * @param request   HTTP 请求，用于获取当前登录用户
     * @return 是否标记成功
     */
    @PostMapping("/announcements/read")
    public BaseResponse<Boolean> markAnnouncementRead(@RequestBody AnnouncementIdRequest idRequest,
                                                      HttpServletRequest request) {
        ThrowUtils.throwIf(idRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.markAnnouncementRead(idRequest.getAnnouncementId(), loginUser));
    }

    /**
     * 查询公告阅读状态，仅教师可操作。
     *
     * @param idRequest 公告 ID 请求
     * @param request   HTTP 请求，用于获取当前登录用户
     * @return 公告阅读状态
     */
    @PostMapping("/announcements/read-status")
    public BaseResponse<AnnouncementReadStatusVO> getAnnouncementReadStatus(@RequestBody AnnouncementIdRequest idRequest,
                                                                            HttpServletRequest request) {
        ThrowUtils.throwIf(idRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.getAnnouncementReadStatus(idRequest.getAnnouncementId(), loginUser));
    }

    /**
     * 编辑班级公告，只有发布人可操作。
     *
     * @param updateRequest 编辑公告请求
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 编辑后的公告信息
     */
    @PostMapping("/announcements/update")
    public BaseResponse<ClassAnnouncementVO> updateAnnouncement(@RequestBody AnnouncementUpdateRequest updateRequest,
                                                                HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.updateAnnouncement(updateRequest, loginUser));
    }

    /**
     * 撤回班级公告，只有发布人可操作。
     *
     * @param idRequest 公告 ID 请求
     * @param request   HTTP 请求，用于获取当前登录用户
     * @return 是否撤回成功
     */
    @PostMapping("/announcements/withdraw")
    public BaseResponse<Boolean> withdrawAnnouncement(@RequestBody AnnouncementIdRequest idRequest,
                                                      HttpServletRequest request) {
        ThrowUtils.throwIf(idRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.withdrawAnnouncement(idRequest.getAnnouncementId(), loginUser));
    }

    /**
     * 删除班级公告，发布人可删除自己的公告，教师可删除助教发布的公告。
     *
     * @param idRequest 公告 ID 请求
     * @param request   HTTP 请求，用于获取当前登录用户
     * @return 是否删除成功
     */
    @PostMapping("/announcements/delete")
    public BaseResponse<Boolean> deleteAnnouncement(@RequestBody AnnouncementIdRequest idRequest,
                                                    HttpServletRequest request) {
        ThrowUtils.throwIf(idRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.deleteAnnouncement(idRequest.getAnnouncementId(), loginUser));
    }

    /**
     * 保存班级日历事件，仅教师可操作。
     *
     * @param saveRequest 日历事件保存请求
     * @param request     HTTP 请求，用于获取当前登录用户
     * @return 保存后的日历事件
     */
    @PostMapping("/calendar/save")
    public BaseResponse<ClassCalendarEventVO> saveCalendarEvent(@RequestBody CalendarEventSaveRequest saveRequest,
                                                                HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.saveCalendarEvent(saveRequest, loginUser));
    }

    /**
     * 查询班级日历事件列表。
     *
     * @param classId 班级 ID
     * @param request HTTP 请求，用于获取当前登录用户
     * @return 日历事件列表
     */
    @GetMapping("/{classId}/calendar")
    public BaseResponse<List<ClassCalendarEventVO>> listCalendarEvents(@PathVariable Long classId,
                                                                       HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.listCalendarEvents(classId, loginUser));
    }

    /**
     * 删除班级日历事件，仅教师可操作。
     *
     * @param deleteRequest 删除日历事件请求
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 是否删除成功
     */
    @PostMapping("/calendar/delete")
    public BaseResponse<Boolean> deleteCalendarEvent(@RequestBody CalendarEventDeleteRequest deleteRequest,
                                                     HttpServletRequest request) {
        ThrowUtils.throwIf(deleteRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classSpaceService.deleteCalendarEvent(deleteRequest.getEventId(), loginUser));
    }
}
