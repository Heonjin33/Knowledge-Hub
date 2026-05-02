package org.example.knowledgehub.controller;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.classroom.ClassMemberOperationRequest;
import org.example.knowledgehub.model.dto.classroom.ClassMemberPageRequest;
import org.example.knowledgehub.model.dto.classroom.ClassMemberRemarkRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomCreateRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomIdRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomJoinRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomPageRequest;
import org.example.knowledgehub.model.dto.classroom.ClassroomUpdateRequest;
import org.example.knowledgehub.model.dto.classroom.MyClassRemarkRequest;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.ClassMemberVO;
import org.example.knowledgehub.model.vo.classroom.ClassroomVO;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.service.ClassroomService;
import org.example.knowledgehub.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 班级模块接口控制器。
 * 接口统一挂载在 /api/classroom 下，教师端和学生端共用同一控制器，由服务层做角色和成员权限校验。
 */
@RestController
@RequestMapping("/classroom")
public class ClassroomController {

    @Resource
    private ClassroomService classroomService;

    @Resource
    private UserService userService;

    /**
     * 创建班级。
     * 仅 teacher 或 admin 可创建，创建成功后会返回班级码和本次生成的明文加入密码。
     *
     * @param createRequest 班级创建参数
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 新创建的班级信息
     */
    @PostMapping("/create")
    public BaseResponse<ClassroomVO> createClassroom(@RequestBody ClassroomCreateRequest createRequest,
                                                     HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.createClassroom(createRequest, loginUser));
    }

    /**
     * 教师分页查看自己创建的班级列表。
     *
     * @param pageRequest 分页和筛选参数
     * @param request     HTTP 请求，用于获取当前登录用户
     * @return 班级分页结果
     */
    @PostMapping("/teacher/list")
    public BaseResponse<PageVO<ClassroomVO>> listCreatedClassrooms(@RequestBody(required = false) ClassroomPageRequest pageRequest,
                                                                   HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.listCreatedClassrooms(pageRequest, loginUser));
    }

    /**
     * 修改班级信息。
     * 支持修改名称、简介、封面、人数上限、加入开关和加入截止时间。
     *
     * @param updateRequest 班级更新参数
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 是否修改成功
     */
    @PutMapping("/update")
    public BaseResponse<Boolean> updateClassroom(@RequestBody ClassroomUpdateRequest updateRequest,
                                                 HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.updateClassroom(updateRequest, loginUser));
    }

    /**
     * 教师查看班级学生列表。
     * 列表包含普通学生和助教，不包含老师成员。
     *
     * @param classId     班级 ID
     * @param pageRequest 分页参数
     * @param request     HTTP 请求，用于获取当前登录用户
     * @return 学生分页结果
     */
    @PostMapping("/{classId}/students")
    public BaseResponse<PageVO<ClassMemberVO>> listStudents(@PathVariable Long classId,
                                                            @RequestBody(required = false) ClassMemberPageRequest pageRequest,
                                                            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.listStudents(classId, pageRequest, loginUser));
    }

    /**
     * 查看班级详情。
     * 学生端要求当前用户为班级成员，管理员可直接查看。
     *
     * @param classId 班级 ID
     * @param request HTTP 请求，用于获取当前登录用户
     * @return 班级详情
     */
    @GetMapping("/detail/{classId}")
    public BaseResponse<ClassroomVO> getClassroomDetail(@PathVariable Long classId,
                                                        HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.getClassroomDetail(classId, loginUser));
    }

    /**
     * 教师移除学生或助教。
     *
     * @param operationRequest 班级 ID 和用户 ID
     * @param request          HTTP 请求，用于获取当前登录用户
     * @return 是否移除成功
     */
    @PostMapping("/remove-student")
    public BaseResponse<Boolean> removeStudent(@RequestBody ClassMemberOperationRequest operationRequest,
                                               HttpServletRequest request) {
        ThrowUtils.throwIf(operationRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.removeStudent(
                operationRequest.getClassId(),
                operationRequest.getUserId(),
                loginUser
        ));
    }

    /**
     * 停用班级。
     * 停用后班级数据保留，但不可继续加入和使用。
     *
     * @param classroomIdRequest 班级 ID 请求
     * @param request            HTTP 请求，用于获取当前登录用户
     * @return 是否停用成功
     */
    @PostMapping("/disable")
    public BaseResponse<Boolean> disableClassroom(@RequestBody ClassroomIdRequest classroomIdRequest,
                                                  HttpServletRequest request) {
        ThrowUtils.throwIf(classroomIdRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.changeClassroomStatus(classroomIdRequest.getClassId(), 0, loginUser));
    }

    /**
     * 启用班级。
     *
     * @param classroomIdRequest 班级 ID 请求
     * @param request            HTTP 请求，用于获取当前登录用户
     * @return 是否启用成功
     */
    @PostMapping("/enable")
    public BaseResponse<Boolean> enableClassroom(@RequestBody ClassroomIdRequest classroomIdRequest,
                                                 HttpServletRequest request) {
        ThrowUtils.throwIf(classroomIdRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.changeClassroomStatus(classroomIdRequest.getClassId(), 1, loginUser));
    }

    /**
     * 删除班级。
     * 当前实现为逻辑删除。
     *
     * @param classroomIdRequest 班级 ID 请求
     * @param request            HTTP 请求，用于获取当前登录用户
     * @return 是否删除成功
     */
    @PostMapping("/delete")
    public BaseResponse<Boolean> deleteClassroom(@RequestBody ClassroomIdRequest classroomIdRequest,
                                                 HttpServletRequest request) {
        ThrowUtils.throwIf(classroomIdRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.deleteClassroom(classroomIdRequest.getClassId(), loginUser));
    }

    /**
     * 根据班级码和加入密码加入班级。
     * 学生以 user 角色加入，老师或管理员加入时写入老师成员身份。
     *
     * @param joinRequest 班级码和加入密码
     * @param request     HTTP 请求，用于获取当前登录用户
     * @return 加入后的班级信息
     */
    @PostMapping("/join")
    public BaseResponse<ClassroomVO> joinClassroom(@RequestBody ClassroomJoinRequest joinRequest,
                                                   HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.joinClassroom(joinRequest, loginUser));
    }

    /**
     * 根据班级码查询班级公开信息。
     *
     * @param code 班级码
     * @return 班级信息
     */
    @GetMapping("/code/{code}")
    public BaseResponse<ClassroomVO> getClassroomByCode(@PathVariable String code) {
        return ResultUtils.success(classroomService.getClassroomByCode(code));
    }

    /**
     * 查看当前用户加入的班级列表。
     *
     * @param pageRequest 分页和筛选参数
     * @param request     HTTP 请求，用于获取当前登录用户
     * @return 班级分页结果
     */
    @PostMapping("/my/list")
    public BaseResponse<PageVO<ClassroomVO>> listJoinedClassrooms(@RequestBody(required = false) ClassroomPageRequest pageRequest,
                                                                  HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.listJoinedClassrooms(pageRequest, loginUser));
    }

    /**
     * 当前用户退出班级。
     *
     * @param classroomIdRequest 班级 ID 请求
     * @param request            HTTP 请求，用于获取当前登录用户
     * @return 是否退出成功
     */
    @PostMapping("/exit")
    public BaseResponse<Boolean> exitClassroom(@RequestBody ClassroomIdRequest classroomIdRequest,
                                               HttpServletRequest request) {
        ThrowUtils.throwIf(classroomIdRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.exitClassroom(classroomIdRequest.getClassId(), loginUser));
    }

    /**
     * 教师修改学生备注。
     *
     * @param remarkRequest 备注更新参数
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 是否更新成功
     */
    @PostMapping("/teacher-remark")
    public BaseResponse<Boolean> updateTeacherRemark(@RequestBody ClassMemberRemarkRequest remarkRequest,
                                                     HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.updateTeacherRemark(remarkRequest, loginUser));
    }

    /**
     * 当前用户修改自己在班级里的备注。
     *
     * @param remarkRequest 备注更新参数
     * @param request       HTTP 请求，用于获取当前登录用户
     * @return 是否更新成功
     */
    @PostMapping("/my-remark")
    public BaseResponse<Boolean> updateMyRemark(@RequestBody MyClassRemarkRequest remarkRequest,
                                                HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.updateMyRemark(remarkRequest, loginUser));
    }

    /**
     * 教师设置助教。
     *
     * @param operationRequest 班级 ID 和用户 ID
     * @param request          HTTP 请求，用于获取当前登录用户
     * @return 是否设置成功
     */
    @PostMapping("/assistant/set")
    public BaseResponse<Boolean> setAssistant(@RequestBody ClassMemberOperationRequest operationRequest,
                                              HttpServletRequest request) {
        ThrowUtils.throwIf(operationRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.setAssistant(
                operationRequest.getClassId(),
                operationRequest.getUserId(),
                loginUser
        ));
    }

    /**
     * 教师取消助教身份。
     *
     * @param operationRequest 班级 ID 和用户 ID
     * @param request          HTTP 请求，用于获取当前登录用户
     * @return 是否取消成功
     */
    @PostMapping("/assistant/cancel")
    public BaseResponse<Boolean> cancelAssistant(@RequestBody ClassMemberOperationRequest operationRequest,
                                                 HttpServletRequest request) {
        ThrowUtils.throwIf(operationRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(classroomService.cancelAssistant(
                operationRequest.getClassId(),
                operationRequest.getUserId(),
                loginUser
        ));
    }
}
