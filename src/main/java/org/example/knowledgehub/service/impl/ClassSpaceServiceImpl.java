package org.example.knowledgehub.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.ClassAnnouncementMapper;
import org.example.knowledgehub.mapper.ClassAnnouncementReadMapper;
import org.example.knowledgehub.mapper.ClassCalendarEventMapper;
import org.example.knowledgehub.mapper.ClassMemberMapper;
import org.example.knowledgehub.mapper.ClassSharedFileMapper;
import org.example.knowledgehub.model.dto.classspace.AnnouncementCreateRequest;
import org.example.knowledgehub.model.dto.classspace.AnnouncementUpdateRequest;
import org.example.knowledgehub.model.dto.classspace.CalendarEventSaveRequest;
import org.example.knowledgehub.model.entity.ClassAnnouncement;
import org.example.knowledgehub.model.entity.ClassAnnouncementRead;
import org.example.knowledgehub.model.entity.ClassCalendarEvent;
import org.example.knowledgehub.model.entity.ClassMember;
import org.example.knowledgehub.model.entity.ClassSharedFile;
import org.example.knowledgehub.model.entity.Classroom;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.ClassMemberVO;
import org.example.knowledgehub.model.vo.classspace.AnnouncementReadStatusVO;
import org.example.knowledgehub.model.vo.classspace.ClassAnnouncementVO;
import org.example.knowledgehub.model.vo.classspace.ClassCalendarEventVO;
import org.example.knowledgehub.model.vo.classspace.ClassSharedFileVO;
import org.example.knowledgehub.service.ClassSpaceService;
import org.example.knowledgehub.service.ClassroomService;
import org.example.knowledgehub.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 班级空间业务服务实现。
 * 负责班级成员可见性、共享文件、公告阅读状态和日历事件的权限校验与数据组装。
 */
@Service
@Slf4j
public class ClassSpaceServiceImpl implements ClassSpaceService {

    /**
     * 班级成员角色：学生。
     */
    private static final int MEMBER_ROLE_STUDENT = 0;

    /**
     * 班级成员角色：教师。
     */
    private static final int MEMBER_ROLE_TEACHER = 1;

    /**
     * 班级成员角色：助教。
     */
    private static final int MEMBER_ROLE_ASSISTANT = 2;

    /**
     * 班级成员状态：正常。
     */
    private static final int MEMBER_STATUS_NORMAL = 1;

    /**
     * 公告状态：已撤回。
     */
    private static final int ANNOUNCEMENT_STATUS_WITHDRAWN = 0;

    /**
     * 公告状态：已发布。
     */
    private static final int ANNOUNCEMENT_STATUS_PUBLISHED = 1;

    /**
     * 班级共享文件最大大小：20MB。
     */
    private static final long MAX_SHARED_FILE_SIZE = 20L * 1024 * 1024;

    /**
     * 班级共享文件本地保存目录。
     */
    private static final Path CLASS_FILE_STORAGE_DIR = Path.of("data/class-space/files");

    @Resource
    private ClassroomService classroomService;

    @Resource
    private UserService userService;

    @Resource
    private ClassMemberMapper classMemberMapper;

    @Resource
    private ClassSharedFileMapper classSharedFileMapper;

    @Resource
    private ClassAnnouncementMapper classAnnouncementMapper;

    @Resource
    private ClassAnnouncementReadMapper classAnnouncementReadMapper;

    @Resource
    private ClassCalendarEventMapper classCalendarEventMapper;

    /**
     * 查询班级空间成员列表。
     */
    @Override
    public List<ClassMemberVO> listMembers(Long classId, User loginUser) {
        requireClassMemberOrAdmin(classId, loginUser);
        List<ClassMember> members = listNormalMembers(classId);
        return toMemberVOList(members);
    }

    /**
     * 上传班级共享文件。
     */
    @Override
    public ClassSharedFileVO uploadFile(Long classId, MultipartFile file, String description, User loginUser) {
        ThrowUtils.throwIf(classId == null, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(file == null || file.isEmpty(), ErrorCode.PARAMS_ERROR, "请选择要上传的文件");
        ThrowUtils.throwIf(file.getSize() > MAX_SHARED_FILE_SIZE, ErrorCode.PARAMS_ERROR, "共享文件不能超过 20MB");
        requireClassTeacher(classId, loginUser);

        String originalName = file.getOriginalFilename();
        ThrowUtils.throwIf(StrUtil.isBlank(originalName), ErrorCode.PARAMS_ERROR, "文件名不能为空");
        String suffix = getFileSuffix(originalName);
        String savedName = UUID.randomUUID() + (StrUtil.isBlank(suffix) ? "" : "." + suffix);

        try {
            Files.createDirectories(CLASS_FILE_STORAGE_DIR);
            Path savedPath = CLASS_FILE_STORAGE_DIR.resolve(savedName).normalize();
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, savedPath, StandardCopyOption.REPLACE_EXISTING);
            }

            LocalDateTime now = LocalDateTime.now();
            ClassSharedFile sharedFile = new ClassSharedFile();
            sharedFile.setClassId(classId);
            sharedFile.setUploaderId(loginUser.getId());
            sharedFile.setFileName(savedName);
            sharedFile.setOriginalName(originalName);
            sharedFile.setFilePath(savedPath.toString());
            sharedFile.setContentType(file.getContentType());
            sharedFile.setFileSize(file.getSize());
            sharedFile.setDescription(trimToNull(description));
            sharedFile.setIsDelete(0);
            sharedFile.setCreateTime(now);
            sharedFile.setUpdateTime(now);
            int inserted = classSharedFileMapper.insert(sharedFile);
            ThrowUtils.throwIf(inserted <= 0, ErrorCode.OPERATION_ERROR, "共享文件保存失败");
            return toFileVO(sharedFile, loginUser);
        } catch (IOException e) {
            log.error("Failed to upload class shared file", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "共享文件上传失败");
        }
    }

    /**
     * 查询班级共享文件列表。
     */
    @Override
    public List<ClassSharedFileVO> listFiles(Long classId, User loginUser) {
        requireClassMemberOrAdmin(classId, loginUser);
        List<ClassSharedFile> files = classSharedFileMapper.selectList(new QueryWrapper<ClassSharedFile>()
                .eq("class_id", classId)
                .orderByDesc("create_time"));
        if (CollUtil.isEmpty(files)) {
            return Collections.emptyList();
        }
        Map<Long, User> userMap = loadUsers(files.stream().map(ClassSharedFile::getUploaderId).toList());
        return files.stream().map(file -> toFileVO(file, userMap.get(file.getUploaderId()))).toList();
    }

    /**
     * 获取共享文件下载信息。
     */
    @Override
    public ClassSharedFile getDownloadFile(Long fileId, User loginUser) {
        ClassSharedFile file = getExistingFile(fileId);
        requireClassMemberOrAdmin(file.getClassId(), loginUser);
        ThrowUtils.throwIf(StrUtil.isBlank(file.getFilePath()) || !Files.exists(Path.of(file.getFilePath())),
                ErrorCode.NOT_FOUND_ERROR, "共享文件不存在");
        return file;
    }

    /**
     * 删除班级共享文件。
     */
    @Override
    public Boolean deleteFile(Long fileId, User loginUser) {
        ClassSharedFile file = getExistingFile(fileId);
        requireClassTeacher(file.getClassId(), loginUser);
        boolean removed = classSharedFileMapper.deleteById(fileId) > 0;
        if (removed && StrUtil.isNotBlank(file.getFilePath())) {
            try {
                Files.deleteIfExists(Path.of(file.getFilePath()));
            } catch (IOException e) {
                log.warn("Failed to delete local class shared file: {}", file.getFilePath(), e);
            }
        }
        return removed;
    }

    /**
     * 发布班级公告。
     */
    @Override
    public ClassAnnouncementVO createAnnouncement(AnnouncementCreateRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null || request.getClassId() == null, ErrorCode.PARAMS_ERROR);
        validateAnnouncement(request.getTitle(), request.getContent(), request.getPinned());
        requireClassTeacherOrAssistant(request.getClassId(), loginUser);

        LocalDateTime now = LocalDateTime.now();
        ClassAnnouncement announcement = new ClassAnnouncement();
        announcement.setClassId(request.getClassId());
        announcement.setPublisherId(loginUser.getId());
        announcement.setTitle(request.getTitle().trim());
        announcement.setContent(request.getContent().trim());
        announcement.setPinned(request.getPinned() == null ? 0 : request.getPinned());
        announcement.setPublishTime(request.getPublishTime() == null ? now : request.getPublishTime());
        announcement.setStatus(ANNOUNCEMENT_STATUS_PUBLISHED);
        announcement.setIsDelete(0);
        announcement.setCreateTime(now);
        announcement.setUpdateTime(now);
        int inserted = classAnnouncementMapper.insert(announcement);
        ThrowUtils.throwIf(inserted <= 0, ErrorCode.OPERATION_ERROR, "公告发布失败");
        return toAnnouncementVO(announcement, loginUser, loginUser);
    }

    /**
     * 查询班级公告列表。
     */
    @Override
    public List<ClassAnnouncementVO> listAnnouncements(Long classId, User loginUser) {
        requireClassMemberOrAdmin(classId, loginUser);
        List<ClassAnnouncement> announcements = classAnnouncementMapper.selectList(new QueryWrapper<ClassAnnouncement>()
                .eq("class_id", classId)
                .orderByDesc("pinned")
                .orderByDesc("publish_time")
                .orderByDesc("create_time"));
        if (CollUtil.isEmpty(announcements)) {
            return Collections.emptyList();
        }

        Map<Long, User> publisherMap = loadUsers(announcements.stream().map(ClassAnnouncement::getPublisherId).toList());
        Set<Long> readAnnouncementIds = classAnnouncementReadMapper.selectList(new QueryWrapper<ClassAnnouncementRead>()
                        .eq("class_id", classId)
                        .eq("user_id", loginUser.getId()))
                .stream()
                .map(ClassAnnouncementRead::getAnnouncementId)
                .collect(Collectors.toSet());
        long memberCount = countNormalMembers(classId);

        return announcements.stream()
                .map(item -> {
                    ClassAnnouncementVO vo = toAnnouncementVO(item, publisherMap.get(item.getPublisherId()), loginUser);
                    vo.setRead(readAnnouncementIds.contains(item.getId()));
                    long readCount = countAnnouncementReads(item.getId());
                    vo.setReadCount(readCount);
                    vo.setUnreadCount(Math.max(memberCount - readCount, 0));
                    return vo;
                })
                .toList();
    }

    /**
     * 标记公告已读。
     */
    @Override
    public Boolean markAnnouncementRead(Long announcementId, User loginUser) {
        ClassAnnouncement announcement = getExistingAnnouncement(announcementId);
        requireClassMemberOrAdmin(announcement.getClassId(), loginUser);
        if (Integer.valueOf(ANNOUNCEMENT_STATUS_WITHDRAWN).equals(announcement.getStatus())) {
            return true;
        }
        ClassAnnouncementRead existing = classAnnouncementReadMapper.selectOne(new QueryWrapper<ClassAnnouncementRead>()
                .eq("announcement_id", announcementId)
                .eq("user_id", loginUser.getId())
                .last("LIMIT 1"));
        if (existing != null) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        ClassAnnouncementRead read = new ClassAnnouncementRead();
        read.setAnnouncementId(announcementId);
        read.setClassId(announcement.getClassId());
        read.setUserId(loginUser.getId());
        read.setReadTime(now);
        read.setIsDelete(0);
        read.setCreateTime(now);
        read.setUpdateTime(now);
        return classAnnouncementReadMapper.insert(read) > 0;
    }

    /**
     * 查询公告阅读状态。
     */
    @Override
    public AnnouncementReadStatusVO getAnnouncementReadStatus(Long announcementId, User loginUser) {
        ClassAnnouncement announcement = getExistingAnnouncement(announcementId);
        requireClassTeacher(announcement.getClassId(), loginUser);

        List<ClassMember> members = listNormalMembers(announcement.getClassId());
        Set<Long> readUserIds = classAnnouncementReadMapper.selectList(new QueryWrapper<ClassAnnouncementRead>()
                        .eq("announcement_id", announcementId))
                .stream()
                .map(ClassAnnouncementRead::getUserId)
                .collect(Collectors.toSet());

        List<ClassMember> readMembers = new ArrayList<>();
        List<ClassMember> unreadMembers = new ArrayList<>();
        for (ClassMember member : members) {
            if (readUserIds.contains(member.getUserId())) {
                readMembers.add(member);
            } else {
                unreadMembers.add(member);
            }
        }

        AnnouncementReadStatusVO vo = new AnnouncementReadStatusVO();
        vo.setAnnouncementId(announcementId);
        vo.setReadCount((long) readMembers.size());
        vo.setUnreadCount((long) unreadMembers.size());
        vo.setReadMembers(toMemberVOList(readMembers));
        vo.setUnreadMembers(toMemberVOList(unreadMembers));
        return vo;
    }

    /**
     * 编辑班级公告。
     */
    @Override
    public ClassAnnouncementVO updateAnnouncement(AnnouncementUpdateRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null || request.getAnnouncementId() == null, ErrorCode.PARAMS_ERROR);
        validateAnnouncement(request.getTitle(), request.getContent(), request.getPinned());
        ClassAnnouncement announcement = getExistingAnnouncement(request.getAnnouncementId());
        requireAnnouncementPublisher(announcement, loginUser);
        ThrowUtils.throwIf(Integer.valueOf(ANNOUNCEMENT_STATUS_WITHDRAWN).equals(announcement.getStatus()),
                ErrorCode.OPERATION_ERROR, "已撤回公告不能编辑");

        announcement.setTitle(request.getTitle().trim());
        announcement.setContent(request.getContent().trim());
        announcement.setPinned(request.getPinned() == null ? 0 : request.getPinned());
        if (request.getPublishTime() != null) {
            announcement.setPublishTime(request.getPublishTime());
        }
        announcement.setUpdateTime(LocalDateTime.now());
        int updated = classAnnouncementMapper.updateById(announcement);
        ThrowUtils.throwIf(updated <= 0, ErrorCode.OPERATION_ERROR, "公告编辑失败");
        return toAnnouncementVO(announcement, getUserOrNull(announcement.getPublisherId()), loginUser);
    }

    /**
     * 撤回班级公告。
     */
    @Override
    public Boolean withdrawAnnouncement(Long announcementId, User loginUser) {
        ClassAnnouncement announcement = getExistingAnnouncement(announcementId);
        requireAnnouncementPublisher(announcement, loginUser);
        announcement.setStatus(ANNOUNCEMENT_STATUS_WITHDRAWN);
        announcement.setUpdateTime(LocalDateTime.now());
        return classAnnouncementMapper.updateById(announcement) > 0;
    }

    /**
     * 删除班级公告。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteAnnouncement(Long announcementId, User loginUser) {
        ClassAnnouncement announcement = getExistingAnnouncement(announcementId);
        boolean self = announcement.getPublisherId().equals(loginUser.getId());
        boolean teacherCanDeleteAssistant = isClassTeacher(announcement.getClassId(), loginUser)
                && isAssistantMember(announcement.getClassId(), announcement.getPublisherId());
        ThrowUtils.throwIf(!self && !teacherCanDeleteAssistant && !isAdmin(loginUser),
                ErrorCode.NO_AUTH_ERROR, "无权删除该公告");
        classAnnouncementReadMapper.delete(new QueryWrapper<ClassAnnouncementRead>()
                .eq("announcement_id", announcementId));
        return classAnnouncementMapper.deleteById(announcementId) > 0;
    }

    /**
     * 保存班级日历事件。
     */
    @Override
    public ClassCalendarEventVO saveCalendarEvent(CalendarEventSaveRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null, ErrorCode.PARAMS_ERROR);
        validateCalendarEvent(request);
        Long classId = request.getClassId();
        if (request.getEventId() != null) {
            ClassCalendarEvent existing = getExistingCalendarEvent(request.getEventId());
            classId = existing.getClassId();
        }
        requireClassTeacher(classId, loginUser);

        LocalDateTime now = LocalDateTime.now();
        ClassCalendarEvent event = request.getEventId() == null
                ? new ClassCalendarEvent()
                : getExistingCalendarEvent(request.getEventId());
        event.setClassId(classId);
        event.setCreatorId(event.getCreatorId() == null ? loginUser.getId() : event.getCreatorId());
        event.setTitle(request.getTitle().trim());
        event.setContent(trimToNull(request.getContent()));
        event.setEventType(StrUtil.blankToDefault(request.getEventType(), "other").trim());
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());
        event.setRelatedId(request.getRelatedId());
        event.setUpdateTime(now);
        if (event.getId() == null) {
            event.setIsDelete(0);
            event.setCreateTime(now);
            int inserted = classCalendarEventMapper.insert(event);
            ThrowUtils.throwIf(inserted <= 0, ErrorCode.OPERATION_ERROR, "日历事件创建失败");
        } else {
            int updated = classCalendarEventMapper.updateById(event);
            ThrowUtils.throwIf(updated <= 0, ErrorCode.OPERATION_ERROR, "日历事件更新失败");
        }
        return toCalendarEventVO(event, getUserOrNull(event.getCreatorId()));
    }

    /**
     * 查询班级日历事件列表。
     */
    @Override
    public List<ClassCalendarEventVO> listCalendarEvents(Long classId, User loginUser) {
        requireClassMemberOrAdmin(classId, loginUser);
        List<ClassCalendarEvent> events = classCalendarEventMapper.selectList(new QueryWrapper<ClassCalendarEvent>()
                .eq("class_id", classId)
                .orderByAsc("start_time")
                .orderByDesc("create_time"));
        if (CollUtil.isEmpty(events)) {
            return Collections.emptyList();
        }
        Map<Long, User> userMap = loadUsers(events.stream().map(ClassCalendarEvent::getCreatorId).toList());
        return events.stream().map(event -> toCalendarEventVO(event, userMap.get(event.getCreatorId()))).toList();
    }

    /**
     * 删除班级日历事件。
     */
    @Override
    public Boolean deleteCalendarEvent(Long eventId, User loginUser) {
        ClassCalendarEvent event = getExistingCalendarEvent(eventId);
        requireClassTeacher(event.getClassId(), loginUser);
        return classCalendarEventMapper.deleteById(eventId) > 0;
    }

    /**
     * 根据 ID 查询有效班级共享文件。
     */
    private ClassSharedFile getExistingFile(Long fileId) {
        ThrowUtils.throwIf(fileId == null || fileId <= 0, ErrorCode.PARAMS_ERROR);
        ClassSharedFile file = classSharedFileMapper.selectById(fileId);
        ThrowUtils.throwIf(file == null, ErrorCode.NOT_FOUND_ERROR, "共享文件不存在");
        return file;
    }

    /**
     * 根据 ID 查询有效公告。
     */
    private ClassAnnouncement getExistingAnnouncement(Long announcementId) {
        ThrowUtils.throwIf(announcementId == null || announcementId <= 0, ErrorCode.PARAMS_ERROR);
        ClassAnnouncement announcement = classAnnouncementMapper.selectById(announcementId);
        ThrowUtils.throwIf(announcement == null, ErrorCode.NOT_FOUND_ERROR, "公告不存在");
        return announcement;
    }

    /**
     * 根据 ID 查询有效日历事件。
     */
    private ClassCalendarEvent getExistingCalendarEvent(Long eventId) {
        ThrowUtils.throwIf(eventId == null || eventId <= 0, ErrorCode.PARAMS_ERROR);
        ClassCalendarEvent event = classCalendarEventMapper.selectById(eventId);
        ThrowUtils.throwIf(event == null, ErrorCode.NOT_FOUND_ERROR, "日历事件不存在");
        return event;
    }

    /**
     * 查询有效班级，不存在时抛出业务异常。
     */
    private Classroom getExistingClassroom(Long classId) {
        ThrowUtils.throwIf(classId == null || classId <= 0, ErrorCode.PARAMS_ERROR);
        Classroom classroom = classroomService.getById(classId);
        ThrowUtils.throwIf(classroom == null, ErrorCode.NOT_FOUND_ERROR, "班级不存在");
        return classroom;
    }

    /**
     * 要求当前用户是班级成员或管理员。
     */
    private ClassMember requireClassMemberOrAdmin(Long classId, User loginUser) {
        ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR);
        getExistingClassroom(classId);
        if (isAdmin(loginUser)) {
            return null;
        }
        ClassMember member = getNormalMember(classId, loginUser.getId());
        ThrowUtils.throwIf(member == null, ErrorCode.NO_AUTH_ERROR, "仅班级成员可访问班级空间");
        return member;
    }

    /**
     * 要求当前用户是班级教师或管理员。
     */
    private void requireClassTeacher(Long classId, User loginUser) {
        ThrowUtils.throwIf(!isClassTeacher(classId, loginUser), ErrorCode.NO_AUTH_ERROR, "仅教师可操作");
    }

    /**
     * 要求当前用户是班级教师、助教或管理员。
     */
    private void requireClassTeacherOrAssistant(Long classId, User loginUser) {
        ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR);
        if (isAdmin(loginUser)) {
            return;
        }
        ClassMember member = getNormalMember(classId, loginUser.getId());
        boolean allowed = member != null && (Integer.valueOf(MEMBER_ROLE_TEACHER).equals(member.getMemberRole())
                || Integer.valueOf(MEMBER_ROLE_ASSISTANT).equals(member.getMemberRole()));
        ThrowUtils.throwIf(!allowed, ErrorCode.NO_AUTH_ERROR, "仅教师和助教可发布公告");
    }

    /**
     * 要求当前用户是公告发布人。
     */
    private void requireAnnouncementPublisher(ClassAnnouncement announcement, User loginUser) {
        ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR);
        ThrowUtils.throwIf(!announcement.getPublisherId().equals(loginUser.getId()),
                ErrorCode.NO_AUTH_ERROR, "只有发布人可操作该公告");
    }

    /**
     * 判断当前用户是否是班级教师或管理员。
     */
    private boolean isClassTeacher(Long classId, User loginUser) {
        if (loginUser == null || loginUser.getId() == null) {
            return false;
        }
        Classroom classroom = getExistingClassroom(classId);
        if (isAdmin(loginUser) || loginUser.getId().equals(classroom.getTeacherId())) {
            return true;
        }
        ClassMember member = getNormalMember(classId, loginUser.getId());
        return member != null && Integer.valueOf(MEMBER_ROLE_TEACHER).equals(member.getMemberRole());
    }

    /**
     * 判断指定用户是否是班级助教。
     */
    private boolean isAssistantMember(Long classId, Long userId) {
        ClassMember member = getNormalMember(classId, userId);
        return member != null && Integer.valueOf(MEMBER_ROLE_ASSISTANT).equals(member.getMemberRole());
    }

    /**
     * 判断当前用户是否是系统管理员。
     */
    private boolean isAdmin(User user) {
        return user != null && UserConstant.ADMIN_ROLE.equals(user.getRole());
    }

    /**
     * 查询某个用户在班级中的正常成员记录。
     */
    private ClassMember getNormalMember(Long classId, Long userId) {
        return classMemberMapper.selectOne(new QueryWrapper<ClassMember>()
                .eq("class_id", classId)
                .eq("user_id", userId)
                .eq("status", MEMBER_STATUS_NORMAL)
                .last("LIMIT 1"));
    }

    /**
     * 查询班级所有正常成员。
     */
    private List<ClassMember> listNormalMembers(Long classId) {
        return classMemberMapper.selectList(new QueryWrapper<ClassMember>()
                .eq("class_id", classId)
                .eq("status", MEMBER_STATUS_NORMAL)
                .orderByAsc("join_time"));
    }

    /**
     * 统计班级正常成员数。
     */
    private long countNormalMembers(Long classId) {
        return classMemberMapper.selectCount(new QueryWrapper<ClassMember>()
                .eq("class_id", classId)
                .eq("status", MEMBER_STATUS_NORMAL));
    }

    /**
     * 统计指定公告已读人数。
     */
    private long countAnnouncementReads(Long announcementId) {
        return classAnnouncementReadMapper.selectCount(new QueryWrapper<ClassAnnouncementRead>()
                .eq("announcement_id", announcementId));
    }

    /**
     * 校验公告基础字段。
     */
    private void validateAnnouncement(String title, String content, Integer pinned) {
        ThrowUtils.throwIf(StrUtil.isBlank(title), ErrorCode.PARAMS_ERROR, "公告标题不能为空");
        ThrowUtils.throwIf(title.trim().length() > 100, ErrorCode.PARAMS_ERROR, "公告标题不能超过100个字符");
        ThrowUtils.throwIf(StrUtil.isBlank(content), ErrorCode.PARAMS_ERROR, "公告内容不能为空");
        ThrowUtils.throwIf(content.trim().length() > 5000, ErrorCode.PARAMS_ERROR, "公告内容不能超过5000个字符");
        ThrowUtils.throwIf(pinned != null && pinned != 0 && pinned != 1, ErrorCode.PARAMS_ERROR, "置顶参数不合法");
    }

    /**
     * 校验日历事件基础字段。
     */
    private void validateCalendarEvent(CalendarEventSaveRequest request) {
        ThrowUtils.throwIf(request.getEventId() == null && request.getClassId() == null, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(StrUtil.isBlank(request.getTitle()), ErrorCode.PARAMS_ERROR, "事件标题不能为空");
        ThrowUtils.throwIf(request.getTitle().trim().length() > 100, ErrorCode.PARAMS_ERROR, "事件标题不能超过100个字符");
        ThrowUtils.throwIf(request.getStartTime() == null, ErrorCode.PARAMS_ERROR, "事件开始时间不能为空");
        if (request.getEndTime() != null) {
            ThrowUtils.throwIf(request.getEndTime().isBefore(request.getStartTime()), ErrorCode.PARAMS_ERROR, "结束时间不能早于开始时间");
        }
    }

    /**
     * 将成员实体列表转换为前端成员响应对象列表。
     */
    private List<ClassMemberVO> toMemberVOList(List<ClassMember> members) {
        if (CollUtil.isEmpty(members)) {
            return Collections.emptyList();
        }
        Map<Long, User> userMap = loadUsers(members.stream().map(ClassMember::getUserId).toList());
        return members.stream().map(member -> {
            ClassMemberVO vo = new ClassMemberVO();
            BeanUtils.copyProperties(member, vo);
            User user = userMap.get(member.getUserId());
            if (user != null) {
                vo.setAccount(user.getAccount());
                vo.setNickname(user.getNickname());
                vo.setAvatar(user.getAvatar());
                vo.setUserRole(user.getRole());
            }
            return vo;
        }).toList();
    }

    /**
     * 将共享文件实体转换为前端响应对象。
     */
    private ClassSharedFileVO toFileVO(ClassSharedFile file, User uploader) {
        ClassSharedFileVO vo = new ClassSharedFileVO();
        BeanUtils.copyProperties(file, vo);
        vo.setUploaderName(displayName(uploader));
        vo.setUploaderAvatar(uploader == null ? null : uploader.getAvatar());
        vo.setDownloadUrl("/api/classroom/space/files/" + file.getId() + "/download");
        vo.setPreviewUrl("/api/classroom/space/files/" + file.getId() + "/preview");
        return vo;
    }

    /**
     * 将公告实体转换为前端响应对象。
     */
    private ClassAnnouncementVO toAnnouncementVO(ClassAnnouncement announcement, User publisher, User loginUser) {
        ClassAnnouncementVO vo = new ClassAnnouncementVO();
        BeanUtils.copyProperties(announcement, vo);
        vo.setPublisherName(displayName(publisher));
        vo.setPublisherAvatar(publisher == null ? null : publisher.getAvatar());
        vo.setRead(false);
        if (loginUser != null && loginUser.getId() != null) {
            vo.setRead(classAnnouncementReadMapper.selectCount(new QueryWrapper<ClassAnnouncementRead>()
                    .eq("announcement_id", announcement.getId())
                    .eq("user_id", loginUser.getId())) > 0);
        }
        vo.setReadCount(countAnnouncementReads(announcement.getId()));
        vo.setUnreadCount(Math.max(countNormalMembers(announcement.getClassId()) - vo.getReadCount(), 0));
        return vo;
    }

    /**
     * 将日历事件实体转换为前端响应对象。
     */
    private ClassCalendarEventVO toCalendarEventVO(ClassCalendarEvent event, User creator) {
        ClassCalendarEventVO vo = new ClassCalendarEventVO();
        BeanUtils.copyProperties(event, vo);
        vo.setCreatorName(displayName(creator));
        vo.setCreatorAvatar(creator == null ? null : creator.getAvatar());
        return vo;
    }

    /**
     * 批量查询用户并转为 Map。
     */
    private Map<Long, User> loadUsers(List<Long> userIds) {
        List<Long> distinctIds = userIds.stream().filter(id -> id != null).distinct().toList();
        if (CollUtil.isEmpty(distinctIds)) {
            return Collections.emptyMap();
        }
        return userService.listByIds(distinctIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 根据用户 ID 查询用户，允许返回 null。
     */
    private User getUserOrNull(Long userId) {
        return userId == null ? null : userService.getById(userId);
    }

    /**
     * 获取用户展示名称。
     */
    private String displayName(User user) {
        if (user == null) {
            return null;
        }
        return StrUtil.blankToDefault(user.getNickname(), user.getAccount());
    }

    /**
     * 获取文件扩展名。
     */
    private String getFileSuffix(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dotIndex + 1).toLowerCase();
    }

    /**
     * 去除字符串两端空格，空白字符串统一转为 null。
     */
    private String trimToNull(String value) {
        return StrUtil.isBlank(value) ? null : value.trim();
    }
}
