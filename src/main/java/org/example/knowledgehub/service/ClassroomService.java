package org.example.knowledgehub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import org.example.knowledgehub.model.dto.classroom.ClassMemberPageRequest;
import org.example.knowledgehub.model.dto.classroom.ClassMemberRemarkRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomCreateRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomJoinRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomPageRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomUpdateRequest;
import org.example.knowledgehub.model.dto.classroom.MyClassRemarkRequest;
import org.example.knowledgehub.model.entity.Classroom;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.ClassMemberVO;
import org.example.knowledgehub.model.vo.classroom.ClassroomVO;
import org.example.knowledgehub.model.vo.classroom.PageVO;

/**
 * 班级业务服务接口。
 * 统一承载教师端和学生端班级相关能力，具体权限由实现类根据当前登录用户校验。
 */
public interface ClassroomService extends IService<Classroom> {

    /**
     * 创建班级，同时生成班级码和加入密码，并把创建老师写入 class_member 表。
     *
     * @param request   班级创建请求
     * @param loginUser 当前登录用户
     * @return 班级信息，包含本次生成的明文加入密码
     */
    ClassroomVO createClassroom(ClassroomCreateRequest request, User loginUser);

    /**
     * 分页查询当前老师创建的班级。
     *
     * @param request   分页和筛选条件
     * @param loginUser 当前登录用户
     * @return 班级分页结果
     */
    PageVO<ClassroomVO> listCreatedClassrooms(ClassroomPageRequest request, User loginUser);

    /**
     * 修改班级基础信息和加入配置。
     *
     * @param request   班级更新请求
     * @param loginUser 当前登录用户
     * @return 是否更新成功
     */
    Boolean updateClassroom(ClassroomUpdateRequest request, User loginUser);

    /**
     * 分页查询某个班级内的学生和助教列表。
     *
     * @param classId   班级 ID
     * @param request   分页条件
     * @param loginUser 当前登录用户
     * @return 成员分页结果
     */
    PageVO<ClassMemberVO> listStudents(Long classId, ClassMemberPageRequest request, User loginUser);

    /**
     * 查看班级详情。学生端要求当前用户必须是班级成员，管理员可直接查看。
     *
     * @param classId   班级 ID
     * @param loginUser 当前登录用户
     * @return 班级详情
     */
    ClassroomVO getClassroomDetail(Long classId, User loginUser);

    /**
     * 从班级中移除学生或助教。
     *
     * @param classId   班级 ID
     * @param userId    被移除用户 ID
     * @param loginUser 当前登录用户
     * @return 是否移除成功
     */
    Boolean removeStudent(Long classId, Long userId, User loginUser);

    /**
     * 启用或停用班级。
     *
     * @param classId   班级 ID
     * @param status    目标状态：0-停用，1-正常
     * @param loginUser 当前登录用户
     * @return 是否修改成功
     */
    Boolean changeClassroomStatus(Long classId, Integer status, User loginUser);

    /**
     * 逻辑删除班级。
     *
     * @param classId   班级 ID
     * @param loginUser 当前登录用户
     * @return 是否删除成功
     */
    Boolean deleteClassroom(Long classId, User loginUser);

    /**
     * 根据班级码和加入密码加入班级。
     * 如果成员记录已存在且为已退出状态，则恢复原记录，避免唯一索引冲突。
     *
     * @param request   加入班级请求
     * @param loginUser 当前登录用户
     * @return 加入后的班级信息
     */
    ClassroomVO joinClassroom(ClassroomJoinRequest request, User loginUser);

    /**
     * 根据班级码查询班级公开信息。
     *
     * @param code 班级码
     * @return 班级信息
     */
    ClassroomVO getClassroomByCode(String code);

    /**
     * 分页查询当前用户已加入的班级。
     *
     * @param request   分页和筛选条件
     * @param loginUser 当前登录用户
     * @return 班级分页结果
     */
    PageVO<ClassroomVO> listJoinedClassrooms(ClassroomPageRequest request, User loginUser);

    /**
     * 当前用户退出班级。班级创建老师不能退出自己创建的班级。
     *
     * @param classId   班级 ID
     * @param loginUser 当前登录用户
     * @return 是否退出成功
     */
    Boolean exitClassroom(Long classId, User loginUser);

    /**
     * 老师修改某个学生或助教的备注。
     *
     * @param request   备注更新请求
     * @param loginUser 当前登录用户
     * @return 是否更新成功
     */
    Boolean updateTeacherRemark(ClassMemberRemarkRequest request, User loginUser);

    /**
     * 当前用户修改自己在班级里的备注。
     *
     * @param request   备注更新请求
     * @param loginUser 当前登录用户
     * @return 是否更新成功
     */
    Boolean updateMyRemark(MyClassRemarkRequest request, User loginUser);

    /**
     * 将班级成员设置为助教。
     *
     * @param classId   班级 ID
     * @param userId    被设置用户 ID
     * @param loginUser 当前登录用户
     * @return 是否设置成功
     */
    Boolean setAssistant(Long classId, Long userId, User loginUser);

    /**
     * 取消班级成员的助教身份，恢复为学生身份。
     *
     * @param classId   班级 ID
     * @param userId    被取消用户 ID
     * @param loginUser 当前登录用户
     * @return 是否取消成功
     */
    Boolean cancelAssistant(Long classId, Long userId, User loginUser);
}
