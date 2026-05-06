package org.example.knowledgehub.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.ClassMemberMapper;
import org.example.knowledgehub.mapper.ClassroomMapper;
import org.example.knowledgehub.model.dto.classroom.ClassMemberPageRequest;
import org.example.knowledgehub.model.dto.classroom.ClassMemberRemarkRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomCreateRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomJoinRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomPageRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomUpdateRequest;
import org.example.knowledgehub.model.dto.classroom.MyClassRemarkRequest;
import org.example.knowledgehub.model.entity.ClassMember;
import org.example.knowledgehub.model.entity.Classroom;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.ClassMemberVO;
import org.example.knowledgehub.model.vo.classroom.ClassroomVO;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.service.ClassroomService;
import org.example.knowledgehub.service.UserService;
import org.example.knowledgehub.utils.PasswordUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 班级模块业务实现。
 * 负责班级创建、加入、成员管理、角色控制、状态变更等核心业务逻辑。
 */
@Service
public class ClassroomServiceImpl extends ServiceImpl<ClassroomMapper, Classroom> implements ClassroomService {

    /**
     * 班级成员身份：学生。
     */
    private static final int MEMBER_ROLE_STUDENT = 0;
    /**
     * 班级成员身份：老师。
     */
    private static final int MEMBER_ROLE_TEACHER = 1;
    /**
     * 班级成员身份：助教。
     */
    private static final int MEMBER_ROLE_ASSISTANT = 2;

    /**
     * 成员状态：已退出。
     */
    private static final int MEMBER_STATUS_EXITED = 0;
    /**
     * 成员状态：正常。
     */
    private static final int MEMBER_STATUS_NORMAL = 1;
    /**
     * 成员状态：被老师移出。
     */
    private static final int MEMBER_STATUS_REMOVED = 2;

    /**
     * 班级状态：停用。
     */
    private static final int CLASSROOM_STATUS_DISABLED = 0;
    /**
     * 班级状态：正常。
     */
    private static final int CLASSROOM_STATUS_NORMAL = 1;

    @Resource
    private ClassMemberMapper classMemberMapper;

    @Resource
    private UserService userService;

    /**
     * 创建班级，并把创建者同步写入班级成员表。
     * 整个方法使用事务，确保班级记录和老师成员记录同时成功或同时回滚。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ClassroomVO createClassroom(ClassroomCreateRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null, ErrorCode.PARAMS_ERROR);
        requireTeacherOrAdmin(loginUser);
        validateClassroomBase(request.getName(), request.getMaxStudentCount(), request.getJoinEnabled());

        // 班级码需要唯一；加入密码只在创建响应中返回明文，数据库仅保存哈希。
        String code = generateUniqueCode();
        String joinPassword = resolveJoinPassword(request.getJoinPassword());

        Classroom classroom = new Classroom();
        classroom.setName(request.getName().trim());
        classroom.setCode(code);
        classroom.setJoinPasswordHash(PasswordUtils.encryptPassword(joinPassword));
        classroom.setJoinPassword(joinPassword);
        classroom.setTeacherId(loginUser.getId());
        classroom.setDescription(trimToNull(request.getDescription()));
        classroom.setCoverUrl(trimToNull(request.getCoverUrl()));
        classroom.setStudentCount(0);
        classroom.setMaxStudentCount(request.getMaxStudentCount());
        classroom.setJoinEnabled(request.getJoinEnabled() == null ? 1 : request.getJoinEnabled());
        classroom.setJoinExpireTime(request.getJoinExpireTime());
        classroom.setStatus(CLASSROOM_STATUS_NORMAL);
        boolean saved = this.save(classroom);
        ThrowUtils.throwIf(!saved, ErrorCode.OPERATION_ERROR, "班级创建失败");

        // 老师创建班级后必须成为班级成员，方便后续统一用成员表判断班级关系。
        ClassMember teacherMember = new ClassMember();
        teacherMember.setClassId(classroom.getId());
        teacherMember.setUserId(loginUser.getId());
        teacherMember.setMemberRole(MEMBER_ROLE_TEACHER);
        teacherMember.setStatus(MEMBER_STATUS_NORMAL);
        int inserted = classMemberMapper.insert(teacherMember);
        ThrowUtils.throwIf(inserted <= 0, ErrorCode.OPERATION_ERROR, "班级成员初始化失败");

        ClassroomVO vo = toClassroomVO(classroom, loginUser, teacherMember);
        vo.setJoinPassword(joinPassword);
        return vo;
    }

    /**
     * 分页查询当前老师创建的班级。
     */
    @Override
    public PageVO<ClassroomVO> listCreatedClassrooms(ClassroomPageRequest request, User loginUser) {
        requireTeacherOrAdmin(loginUser);
        PageParam page = normalizePage(request);
        QueryWrapper<Classroom> countWrapper = buildClassroomListWrapper(request)
                .eq("teacher_id", loginUser.getId());
        long total = this.count(countWrapper);
        List<Classroom> records = Collections.emptyList();
        if (total > 0) {
            QueryWrapper<Classroom> queryWrapper = buildClassroomListWrapper(request)
                    .eq("teacher_id", loginUser.getId())
                    .orderByDesc("update_time")
                    .last(page.limitSql());
            records = this.list(queryWrapper);
        }
        return buildClassroomPage(records, total, page, loginUser);
    }

    /**
     * 修改班级基础信息和加入配置。
     */
    @Override
    public Boolean updateClassroom(ClassroomUpdateRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null || request.getClassId() == null, ErrorCode.PARAMS_ERROR);
        Classroom classroom = getExistingClassroom(request.getClassId());
        requireClassOwnerOrAdmin(classroom, loginUser);

        Classroom update = new Classroom();
        update.setId(classroom.getId());
        boolean hasUpdate = false;
        boolean clearJoinExpireTime = false;
        // 仅更新请求中显式传入的字段，避免覆盖未提交的班级配置。
        if (StrUtil.isNotBlank(request.getName())) {
            validateClassroomBase(request.getName(), request.getMaxStudentCount(), request.getJoinEnabled());
            update.setName(request.getName().trim());
            hasUpdate = true;
        }
        if (request.getDescription() != null) {
            update.setDescription(trimToNull(request.getDescription()));
            hasUpdate = true;
        }
        if (request.getCoverUrl() != null) {
            update.setCoverUrl(trimToNull(request.getCoverUrl()));
            hasUpdate = true;
        }
        if (request.getMaxStudentCount() != null) {
            ThrowUtils.throwIf(request.getMaxStudentCount() < classroom.getStudentCount(), ErrorCode.PARAMS_ERROR,
                    "人数上限不能小于当前学生数");
            update.setMaxStudentCount(request.getMaxStudentCount());
            hasUpdate = true;
        }
        if (request.getJoinEnabled() != null) {
            ThrowUtils.throwIf(request.getJoinEnabled() != 0 && request.getJoinEnabled() != 1,
                    ErrorCode.PARAMS_ERROR, "加入开关参数不合法");
            update.setJoinEnabled(request.getJoinEnabled());
            hasUpdate = true;
        }
        if (StrUtil.isNotBlank(request.getJoinPassword())) {
            String joinPassword = resolveJoinPassword(request.getJoinPassword());
            update.setJoinPassword(joinPassword);
            update.setJoinPasswordHash(PasswordUtils.encryptPassword(joinPassword));
            hasUpdate = true;
        }
        if (request.getJoinExpireTime() != null) {
            update.setJoinExpireTime(request.getJoinExpireTime());
            hasUpdate = true;
        }
        if (request.getJoinExpireTime() == null && Boolean.TRUE.equals(request.getUpdateJoinExpireTime())) {
            clearJoinExpireTime = true;
        }
        if (!hasUpdate && !clearJoinExpireTime) {
            return true;
        }
        boolean updated = true;
        if (hasUpdate) {
            updated = this.updateById(update);
        }
        if (clearJoinExpireTime) {
            updated = this.update(new UpdateWrapper<Classroom>()
                    .eq("id", classroom.getId())
                    .set("join_expire_time", null)) && updated;
        }
        return updated;
    }

    /**
     * 分页查询班级学生列表。
     * 这里把助教也归入学生列表，方便老师统一管理学生侧成员。
     */
    @Override
    public PageVO<ClassMemberVO> listStudents(Long classId, ClassMemberPageRequest request, User loginUser) {
        Classroom classroom = getExistingClassroom(classId);
        requireClassOwnerOrAdmin(classroom, loginUser);
        PageParam page = normalizePage(request);

        QueryWrapper<ClassMember> countWrapper = new QueryWrapper<ClassMember>()
                .eq("class_id", classId)
                .eq("status", MEMBER_STATUS_NORMAL)
                .in("member_role", MEMBER_ROLE_STUDENT, MEMBER_ROLE_ASSISTANT);
        long total = classMemberMapper.selectCount(countWrapper);
        if (total <= 0) {
            return new PageVO<>(Collections.emptyList(), 0, page.pageSize, page.pageNum, 0);
        }

        QueryWrapper<ClassMember> queryWrapper = new QueryWrapper<ClassMember>()
                .eq("class_id", classId)
                .eq("status", MEMBER_STATUS_NORMAL)
                .in("member_role", MEMBER_ROLE_STUDENT, MEMBER_ROLE_ASSISTANT)
                .orderByAsc("join_time")
                .last(page.limitSql());
        List<ClassMember> members = classMemberMapper.selectList(queryWrapper);
        List<ClassMemberVO> records = toMemberVOList(members);
        return new PageVO<>(records, total, page.pageSize, page.pageNum, pages(total, page.pageSize));
    }

    /**
     * 查看班级详情。
     * 非管理员必须是班级正常成员，防止非成员直接访问班级信息。
     */
    @Override
    public ClassroomVO getClassroomDetail(Long classId, User loginUser) {
        Classroom classroom = getExistingClassroom(classId);
        ClassMember member = getMember(classId, loginUser.getId());
        boolean isAdmin = isAdmin(loginUser);
        ThrowUtils.throwIf(!isAdmin && (member == null || !isNormalMember(member)),
                ErrorCode.NO_AUTH_ERROR, "仅班级成员可查看详情");
        ClassroomVO vo = toClassroomVO(classroom, getUserOrNull(classroom.getTeacherId()), member);
        if (isAdmin || (member != null && MEMBER_ROLE_TEACHER == member.getMemberRole())) {
            vo.setJoinPassword(classroom.getJoinPassword());
        }
        return vo;
    }

    /**
     * 老师移除学生或助教。
     * 移除不会删除成员记录，而是改为“被移出”状态，便于保留历史和阻止再次加入。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean removeStudent(Long classId, Long userId, User loginUser) {
        ThrowUtils.throwIf(classId == null || userId == null, ErrorCode.PARAMS_ERROR);
        Classroom classroom = getExistingClassroom(classId);
        requireClassOwnerOrAdmin(classroom, loginUser);
        ClassMember member = getMember(classId, userId);
        ThrowUtils.throwIf(member == null || !isNormalMember(member),
                ErrorCode.NOT_FOUND_ERROR, "学生不在班级中");
        ThrowUtils.throwIf(MEMBER_ROLE_TEACHER == member.getMemberRole(), ErrorCode.PARAMS_ERROR, "不能移除老师成员");
        member.setStatus(MEMBER_STATUS_REMOVED);
        member.setLeaveTime(LocalDateTime.now());
        member.setOperatorId(loginUser.getId());
        int updated = classMemberMapper.updateById(member);
        if (updated > 0) {
            // 被移出的学生不再计入班级人数。
            decrementStudentCount(classId);
        }
        return updated > 0;
    }

    /**
     * 启用或停用班级。
     */
    @Override
    public Boolean changeClassroomStatus(Long classId, Integer status, User loginUser) {
        ThrowUtils.throwIf(classId == null || status == null, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(status != CLASSROOM_STATUS_DISABLED && status != CLASSROOM_STATUS_NORMAL,
                ErrorCode.PARAMS_ERROR, "班级状态不合法");
        Classroom classroom = getExistingClassroom(classId);
        requireClassOwnerOrAdmin(classroom, loginUser);
        Classroom update = new Classroom();
        update.setId(classId);
        update.setStatus(status);
        return this.updateById(update);
    }

    /**
     * 逻辑删除班级。
     */
    @Override
    public Boolean deleteClassroom(Long classId, User loginUser) {
        ThrowUtils.throwIf(classId == null, ErrorCode.PARAMS_ERROR);
        Classroom classroom = getExistingClassroom(classId);
        requireClassOwnerOrAdmin(classroom, loginUser);
        return this.removeById(classId);
    }

    /**
     * 加入班级。
     * 对已退出成员恢复原记录，对被移出成员拒绝加入，避免 class_id + user_id 唯一索引冲突。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ClassroomVO joinClassroom(ClassroomJoinRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null || StrUtil.hasBlank(request.getCode(), request.getJoinPassword()),
                ErrorCode.PARAMS_ERROR);
        Classroom classroom = getClassroomByCodeInternal(request.getCode());
        validateJoinable(classroom);
        ThrowUtils.throwIf(!PasswordUtils.checkPassword(request.getJoinPassword(), classroom.getJoinPasswordHash()),
                ErrorCode.PARAMS_ERROR, "班级码或加入密码错误");

        int memberRole = isTeacherOrAdmin(loginUser) ? MEMBER_ROLE_TEACHER : MEMBER_ROLE_STUDENT;
        ClassMember existing = getMember(classroom.getId(), loginUser.getId());
        if (existing != null) {
            // 已经是正常成员时直接返回，不重复插入成员记录。
            if (isNormalMember(existing)) {
                return toClassroomVOWithVisiblePassword(classroom, getUserOrNull(classroom.getTeacherId()), existing);
            }
            ThrowUtils.throwIf(Integer.valueOf(MEMBER_STATUS_REMOVED).equals(existing.getStatus()),
                    ErrorCode.FORBIDDEN_ERROR, "你已被移出该班级，无法重新加入");
            if (memberRole != MEMBER_ROLE_TEACHER) {
                validateCapacity(classroom);
            }
            // 退出后重新加入时恢复原成员记录，避免唯一索引冲突。
            existing.setStatus(MEMBER_STATUS_NORMAL);
            existing.setMemberRole(memberRole);
            existing.setJoinTime(LocalDateTime.now());
            existing.setLeaveTime(null);
            existing.setOperatorId(null);
            int updated = classMemberMapper.updateById(existing);
            ThrowUtils.throwIf(updated <= 0, ErrorCode.OPERATION_ERROR, "加入班级失败");
            if (memberRole != MEMBER_ROLE_TEACHER) {
                incrementStudentCount(classroom.getId());
            }
            return toClassroomVOWithVisiblePassword(classroom, getUserOrNull(classroom.getTeacherId()), existing);
        }

        // 首次加入才插入新成员记录，并且只有学生身份需要占用学生人数名额。
        if (memberRole != MEMBER_ROLE_TEACHER) {
            validateCapacity(classroom);
        }
        ClassMember member = new ClassMember();
        member.setClassId(classroom.getId());
        member.setUserId(loginUser.getId());
        member.setMemberRole(memberRole);
        member.setStatus(MEMBER_STATUS_NORMAL);
        int inserted = classMemberMapper.insert(member);
        ThrowUtils.throwIf(inserted <= 0, ErrorCode.OPERATION_ERROR, "加入班级失败");
        if (memberRole != MEMBER_ROLE_TEACHER) {
            incrementStudentCount(classroom.getId());
        }
        return toClassroomVOWithVisiblePassword(classroom, getUserOrNull(classroom.getTeacherId()), member);
    }

    /**
     * 根据班级码查询班级公开信息。
     */
    @Override
    public ClassroomVO getClassroomByCode(String code) {
        ThrowUtils.throwIf(StrUtil.isBlank(code), ErrorCode.PARAMS_ERROR);
        Classroom classroom = getClassroomByCodeInternal(code);
        return toClassroomVO(classroom, getUserOrNull(classroom.getTeacherId()), null);
    }

    /**
     * 分页查询当前用户加入的班级。
     */
    @Override
    public PageVO<ClassroomVO> listJoinedClassrooms(ClassroomPageRequest request, User loginUser) {
        PageParam page = normalizePage(request);
        QueryWrapper<ClassMember> countWrapper = new QueryWrapper<ClassMember>()
                .eq("user_id", loginUser.getId())
                .eq("status", MEMBER_STATUS_NORMAL);
        long total = classMemberMapper.selectCount(countWrapper);
        if (total <= 0) {
            return new PageVO<>(Collections.emptyList(), 0, page.pageSize, page.pageNum, 0);
        }

        QueryWrapper<ClassMember> memberWrapper = new QueryWrapper<ClassMember>()
                .eq("user_id", loginUser.getId())
                .eq("status", MEMBER_STATUS_NORMAL)
                .orderByDesc("join_time")
                .last(page.limitSql());
        List<ClassMember> members = classMemberMapper.selectList(memberWrapper);
        if (CollUtil.isEmpty(members)) {
            return new PageVO<>(Collections.emptyList(), total, page.pageSize, page.pageNum, pages(total, page.pageSize));
        }
        // 先查成员关系，再批量查询班级和老师，避免列表接口出现 N+1 查询。
        Map<Long, ClassMember> memberMap = members.stream()
                .collect(Collectors.toMap(ClassMember::getClassId, Function.identity(), (a, b) -> a));
        List<Classroom> classrooms = this.listByIds(memberMap.keySet());
        Map<Long, User> teacherMap = loadUsers(classrooms.stream().map(Classroom::getTeacherId).toList());
        List<ClassroomVO> records = classrooms.stream()
                .map(item -> toClassroomVOWithVisiblePassword(item, teacherMap.get(item.getTeacherId()), memberMap.get(item.getId())))
                .toList();
        return new PageVO<>(records, total, page.pageSize, page.pageNum, pages(total, page.pageSize));
    }

    /**
     * 当前用户退出班级。
     * 班级创建者不能退出自己创建的班级，避免班级失去负责人。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean exitClassroom(Long classId, User loginUser) {
        ThrowUtils.throwIf(classId == null, ErrorCode.PARAMS_ERROR);
        Classroom classroom = getExistingClassroom(classId);
        ClassMember member = getMember(classId, loginUser.getId());
        ThrowUtils.throwIf(member == null || !isNormalMember(member),
                ErrorCode.NOT_FOUND_ERROR, "你不在该班级中");
        ThrowUtils.throwIf(MEMBER_ROLE_TEACHER == member.getMemberRole() && classroom.getTeacherId().equals(loginUser.getId()),
                ErrorCode.FORBIDDEN_ERROR, "班级创建者不能退出自己创建的班级");
        member.setStatus(MEMBER_STATUS_EXITED);
        member.setLeaveTime(LocalDateTime.now());
        int updated = classMemberMapper.updateById(member);
        if (updated > 0 && member.getMemberRole() != MEMBER_ROLE_TEACHER) {
            // 老师身份不计入 student_count，只有学生/助教退出时才减少学生数。
            decrementStudentCount(classId);
        }
        return updated > 0;
    }

    /**
     * 老师修改学生或助教备注。
     */
    @Override
    public Boolean updateTeacherRemark(ClassMemberRemarkRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null || request.getClassId() == null || request.getUserId() == null,
                ErrorCode.PARAMS_ERROR);
        Classroom classroom = getExistingClassroom(request.getClassId());
        requireClassOwnerOrAdmin(classroom, loginUser);
        ClassMember member = getMember(request.getClassId(), request.getUserId());
        ThrowUtils.throwIf(member == null || !isNormalMember(member),
                ErrorCode.NOT_FOUND_ERROR, "成员不在班级中");
        ThrowUtils.throwIf(MEMBER_ROLE_TEACHER == member.getMemberRole(), ErrorCode.PARAMS_ERROR, "不能修改老师备注");
        member.setRemark(trimToNull(request.getRemark()));
        return classMemberMapper.updateById(member) > 0;
    }

    /**
     * 当前用户修改自己在班级内的备注。
     */
    @Override
    public Boolean updateMyRemark(MyClassRemarkRequest request, User loginUser) {
        ThrowUtils.throwIf(request == null || request.getClassId() == null, ErrorCode.PARAMS_ERROR);
        ClassMember member = getMember(request.getClassId(), loginUser.getId());
        ThrowUtils.throwIf(member == null || !isNormalMember(member),
                ErrorCode.NOT_FOUND_ERROR, "你不在该班级中");
        member.setRemark(trimToNull(request.getRemark()));
        return classMemberMapper.updateById(member) > 0;
    }

    /**
     * 设置助教身份。
     */
    @Override
    public Boolean setAssistant(Long classId, Long userId, User loginUser) {
        return changeAssistantRole(classId, userId, loginUser, MEMBER_ROLE_ASSISTANT);
    }

    /**
     * 取消助教身份，恢复为学生身份。
     */
    @Override
    public Boolean cancelAssistant(Long classId, Long userId, User loginUser) {
        return changeAssistantRole(classId, userId, loginUser, MEMBER_ROLE_STUDENT);
    }

    /**
     * 切换学生/助教身份的通用逻辑。
     */
    private Boolean changeAssistantRole(Long classId, Long userId, User loginUser, int targetRole) {
        ThrowUtils.throwIf(classId == null || userId == null, ErrorCode.PARAMS_ERROR);
        Classroom classroom = getExistingClassroom(classId);
        requireClassOwnerOrAdmin(classroom, loginUser);
        ClassMember member = getMember(classId, userId);
        ThrowUtils.throwIf(member == null || !isNormalMember(member),
                ErrorCode.NOT_FOUND_ERROR, "学生不在班级中");
        ThrowUtils.throwIf(MEMBER_ROLE_TEACHER == member.getMemberRole(), ErrorCode.PARAMS_ERROR, "不能设置老师成员");
        member.setMemberRole(targetRole);
        member.setOperatorId(loginUser.getId());
        return classMemberMapper.updateById(member) > 0;
    }

    /**
     * 构造班级列表查询条件。
     */
    private QueryWrapper<Classroom> buildClassroomListWrapper(ClassroomPageRequest request) {
        QueryWrapper<Classroom> wrapper = new QueryWrapper<>();
        if (request != null) {
            wrapper.like(StrUtil.isNotBlank(request.getKeyword()), "name", request.getKeyword());
            wrapper.eq(request.getStatus() != null, "status", request.getStatus());
        }
        return wrapper;
    }

    /**
     * 将班级实体分页结果转换为前端 VO。
     */
    private PageVO<ClassroomVO> buildClassroomPage(List<Classroom> records, long total, PageParam page, User fallbackTeacher) {
        Map<Long, User> teacherMap = loadUsers(records.stream().map(Classroom::getTeacherId).toList());
        List<ClassroomVO> vos = records.stream()
                .map(item -> {
                    ClassroomVO vo = toClassroomVO(item, teacherMap.getOrDefault(item.getTeacherId(), fallbackTeacher), null);
                    vo.setJoinPassword(item.getJoinPassword());
                    return vo;
                })
                .toList();
        return new PageVO<>(vos, total, page.pageSize, page.pageNum, pages(total, page.pageSize));
    }

    /**
     * 将成员实体列表转换为带用户基础信息的成员 VO 列表。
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
     * 将班级实体转换为班级 VO，并按需附加老师信息和当前用户成员信息。
     */
    private ClassroomVO toClassroomVO(Classroom classroom, User teacher, ClassMember member) {
        ClassroomVO vo = new ClassroomVO();
        BeanUtils.copyProperties(classroom, vo);
        vo.setJoinPassword(null);
        if (teacher != null) {
            vo.setTeacherName(StrUtil.blankToDefault(teacher.getNickname(), teacher.getAccount()));
            vo.setTeacherAvatar(teacher.getAvatar());
        }
        if (member != null) {
            vo.setMemberRole(member.getMemberRole());
            vo.setMemberStatus(member.getStatus());
            vo.setRemark(member.getRemark());
        }
        return vo;
    }

    /**
     * 将班级实体转换为 VO，并在当前成员为教师时附带当前加入密码。
     */
    private ClassroomVO toClassroomVOWithVisiblePassword(Classroom classroom, User teacher, ClassMember member) {
        ClassroomVO vo = toClassroomVO(classroom, teacher, member);
        if (member != null && MEMBER_ROLE_TEACHER == member.getMemberRole()) {
            vo.setJoinPassword(classroom.getJoinPassword());
        }
        return vo;
    }

    /**
     * 查询有效班级，不存在时抛出业务异常。
     */
    private Classroom getExistingClassroom(Long classId) {
        ThrowUtils.throwIf(classId == null || classId <= 0, ErrorCode.PARAMS_ERROR);
        Classroom classroom = this.getById(classId);
        ThrowUtils.throwIf(classroom == null, ErrorCode.NOT_FOUND_ERROR, "班级不存在");
        return classroom;
    }

    /**
     * 根据班级码查询班级，不存在时抛出业务异常。
     */
    private Classroom getClassroomByCodeInternal(String code) {
        Classroom classroom = this.getOne(new QueryWrapper<Classroom>()
                .eq("code", code.trim())
                .last("LIMIT 1"));
        ThrowUtils.throwIf(classroom == null, ErrorCode.NOT_FOUND_ERROR, "班级不存在");
        return classroom;
    }

    /**
     * 查询某个用户在某个班级中的成员记录。
     * 这里不按状态过滤，便于处理退出后恢复、被移出后拒绝加入等场景。
     */
    private ClassMember getMember(Long classId, Long userId) {
        return classMemberMapper.selectOne(new QueryWrapper<ClassMember>()
                .eq("class_id", classId)
                .eq("user_id", userId)
                .last("LIMIT 1"));
    }

    /**
     * 根据用户 ID 查询用户，允许返回 null。
     */
    private User getUserOrNull(Long userId) {
        return userId == null ? null : userService.getById(userId);
    }

    /**
     * 批量查询用户并转成 Map，用于列表 VO 组装。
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
     * 校验班级基础参数。
     */
    private void validateClassroomBase(String name, Integer maxStudentCount, Integer joinEnabled) {
        ThrowUtils.throwIf(StrUtil.isBlank(name), ErrorCode.PARAMS_ERROR, "班级名称不能为空");
        ThrowUtils.throwIf(name.trim().length() > 100, ErrorCode.PARAMS_ERROR, "班级名称不能超过100个字符");
        ThrowUtils.throwIf(maxStudentCount != null && maxStudentCount <= 0, ErrorCode.PARAMS_ERROR, "人数上限必须大于0");
        ThrowUtils.throwIf(joinEnabled != null && joinEnabled != 0 && joinEnabled != 1,
                ErrorCode.PARAMS_ERROR, "加入开关参数不合法");
    }

    /**
     * 校验班级是否允许加入。
     */
    /**
     * 获取并校验教师设置的 6 位班级加入密码。
     * 未传入密码时自动生成 6 位大写字母数字密码，保持原有创建班级体验。
     */
    private String resolveJoinPassword(String joinPassword) {
        String password = StrUtil.isBlank(joinPassword) ? RandomUtil.randomStringUpper(6) : joinPassword.trim();
        ThrowUtils.throwIf(password.length() != 6, ErrorCode.PARAMS_ERROR, "加入密码必须为6位");
        ThrowUtils.throwIf(!password.matches("^[A-Za-z0-9]{6}$"), ErrorCode.PARAMS_ERROR, "加入密码只能包含数字或字母");
        return password;
    }

    private void validateJoinable(Classroom classroom) {
        ThrowUtils.throwIf(!Integer.valueOf(CLASSROOM_STATUS_NORMAL).equals(classroom.getStatus()), ErrorCode.FORBIDDEN_ERROR, "班级已停用");
        ThrowUtils.throwIf(classroom.getJoinEnabled() == null || classroom.getJoinEnabled() == 0,
                ErrorCode.FORBIDDEN_ERROR, "班级暂不允许加入");
        ThrowUtils.throwIf(classroom.getJoinExpireTime() != null && LocalDateTime.now().isAfter(classroom.getJoinExpireTime()),
                ErrorCode.FORBIDDEN_ERROR, "班级加入时间已截止");
    }

    /**
     * 校验班级学生人数是否已满。
     */
    private void validateCapacity(Classroom classroom) {
        if (classroom.getMaxStudentCount() != null) {
            ThrowUtils.throwIf(classroom.getStudentCount() != null
                            && classroom.getStudentCount() >= classroom.getMaxStudentCount(),
                    ErrorCode.FORBIDDEN_ERROR, "班级人数已满");
        }
    }

    /**
     * 要求当前用户为老师或管理员。
     */
    private void requireTeacherOrAdmin(User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR);
        ThrowUtils.throwIf(!isTeacherOrAdmin(loginUser), ErrorCode.NO_AUTH_ERROR, "仅老师或管理员可操作");
    }

    /**
     * 要求当前用户为班级创建者或管理员。
     */
    private void requireClassOwnerOrAdmin(Classroom classroom, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR);
        boolean allowed = isAdmin(loginUser) || classroom.getTeacherId().equals(loginUser.getId());
        ThrowUtils.throwIf(!allowed, ErrorCode.NO_AUTH_ERROR, "无权操作该班级");
    }

    /**
     * 判断用户是否为老师或管理员。
     */
    private boolean isTeacherOrAdmin(User user) {
        return user != null && (UserConstant.TEACHER_ROLE.equals(user.getRole()) || isAdmin(user));
    }

    /**
     * 判断用户是否为管理员。
     */
    private boolean isAdmin(User user) {
        return user != null && UserConstant.ADMIN_ROLE.equals(user.getRole());
    }

    /**
     * 判断成员记录是否处于正常状态。
     */
    private boolean isNormalMember(ClassMember member) {
        return member != null && Integer.valueOf(MEMBER_STATUS_NORMAL).equals(member.getStatus());
    }

    /**
     * 生成唯一班级码。
     */
    private String generateUniqueCode() {
        for (int i = 0; i < 20; i++) {
            String code = RandomUtil.randomStringUpper(8);
            Long count = this.count(new QueryWrapper<Classroom>().eq("code", code));
            if (count == 0) {
                return code;
            }
        }
        throw new BusinessException(ErrorCode.OPERATION_ERROR, "班级码生成失败");
    }

    /**
     * 班级学生人数加一。
     */
    private void incrementStudentCount(Long classId) {
        this.update(new UpdateWrapper<Classroom>()
                .eq("id", classId)
                .setSql("student_count = student_count + 1"));
    }

    /**
     * 班级学生人数减一，且确保不会减成负数。
     */
    private void decrementStudentCount(Long classId) {
        this.update(new UpdateWrapper<Classroom>()
                .eq("id", classId)
                .gt("student_count", 0)
                .setSql("student_count = student_count - 1"));
    }

    /**
     * 去除字符串两端空格，空白字符串统一转成 null。
     */
    private String trimToNull(String value) {
        return StrUtil.isBlank(value) ? null : value.trim();
    }

    /**
     * 归一化班级分页参数。
     */
    private PageParam normalizePage(ClassroomPageRequest request) {
        int pageNum = request == null ? 1 : request.getPageNum();
        int pageSize = request == null ? 10 : request.getPageSize();
        return normalizePage(pageNum, pageSize);
    }

    /**
     * 归一化成员分页参数。
     */
    private PageParam normalizePage(ClassMemberPageRequest request) {
        int pageNum = request == null ? 1 : request.getPageNum();
        int pageSize = request == null ? 10 : request.getPageSize();
        return normalizePage(pageNum, pageSize);
    }

    /**
     * 限制分页参数范围，防止异常页码或过大的 pageSize。
     */
    private PageParam normalizePage(int pageNum, int pageSize) {
        pageNum = Math.max(pageNum, 1);
        pageSize = Math.max(1, Math.min(pageSize, 50));
        return new PageParam(pageNum, pageSize);
    }

    /**
     * 计算总页数。
     */
    private long pages(long total, int pageSize) {
        return total == 0 ? 0 : (total + pageSize - 1) / pageSize;
    }

    /**
     * 内部分页参数对象，用于生成 MySQL LIMIT 片段。
     */
    private record PageParam(int pageNum, int pageSize) {
        /**
         * 生成分页 SQL 片段。
         *
         * @return LIMIT offset,pageSize
         */
        String limitSql() {
            int offset = (pageNum - 1) * pageSize;
            return "LIMIT " + offset + "," + pageSize;
        }
    }
}
