package org.example.knowledgehub.controller;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.annotation.AuthCheck;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.user.*;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.user.LoginUserVO;
import org.example.knowledgehub.model.vo.user.UserInformationVO;
import org.example.knowledgehub.service.UserService;
import org.example.knowledgehub.utils.PasswordUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    private UserService userService;

    /**
     * 用户注册
     * @param userRegisterRequest 请求
     * @return 返回用户ID
     */
    @PostMapping("/register")
    public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest) {
        ThrowUtils.throwIf(userRegisterRequest == null, ErrorCode.PARAMS_ERROR);
        String account = userRegisterRequest.getUserAccount();
        String password = userRegisterRequest.getUserPassword();
        String checkedPassword = userRegisterRequest.getCheckPassword();
        String email = userRegisterRequest.getEmail();
        String code = userRegisterRequest.getCode();
        long userId = userService.userRegister(account, password, checkedPassword, email, code);
        return ResultUtils.success(userId);
    }

    /**
     * 用户登录（账号 + 密码）
     */
    @PostMapping("/loginByAccount")
    public BaseResponse<LoginUserVO> userLogin(@RequestBody AccountLoginRequest accountLoginRequest,
                                                 HttpServletRequest httpServletRequest) {
        ThrowUtils.throwIf(accountLoginRequest == null, ErrorCode.PARAMS_ERROR);
        String account = accountLoginRequest.getUserAccount();
        String password = accountLoginRequest.getUserPassword();
        LoginUserVO loginUserVO = userService.userLogin(account, password, httpServletRequest);
        return ResultUtils.success(loginUserVO);
    }

    /**
     * 用户登录（邮箱 + 验证码）
     */
    @PostMapping("/loginByEmail")
    public BaseResponse<LoginUserVO> userLoginByEmail(@RequestBody EmailLoginRequest emailLoginRequest,
                                                       HttpServletRequest httpServletRequest) {
        ThrowUtils.throwIf(emailLoginRequest == null, ErrorCode.PARAMS_ERROR);
        String email = emailLoginRequest.getEmail();
        String code = emailLoginRequest.getCode();
        LoginUserVO loginUserVO = userService.userLoginByEmail(email, code, httpServletRequest);
        return ResultUtils.success(loginUserVO);
    }

    /**
     * 获取当前登录用户
     */
    @GetMapping("/get/login")
    public BaseResponse<LoginUserVO> getLoginUser(HttpServletRequest httpServletRequest){
        User loginUser = userService.getLoginUser(httpServletRequest);
        return ResultUtils.success(userService.getLoginUserVO(loginUser));
    }

    /**
     * 获取当前登录用户完整个人信息（用于回填修改页面）
     */
    @GetMapping("/get")
    public BaseResponse<UserInformationVO> getUserProfile(HttpServletRequest httpServletRequest) {
        UserInformationVO vo = userService.getUserProfile(httpServletRequest);
        return ResultUtils.success(vo);
    }

    /**
     * 用户注销
     */
    @PostMapping("/logout")
    public BaseResponse<Boolean> userLogout(HttpServletRequest httpServletRequest){
        ThrowUtils.throwIf(httpServletRequest == null, ErrorCode.PARAMS_ERROR);
        boolean result = userService.userLogout(httpServletRequest);
        return ResultUtils.success(result);
    }

    /**
     * 用户更新自己个人信息
     *
     * @param request             更新请求
     * @param httpServletRequest 请求
     * @return 返回脱敏后用户完整信息
     */
    @PutMapping("/update")
    public BaseResponse<UserInformationVO> userUpdateProfile(@RequestBody UserUpdateProfileRequest request,
                                                             HttpServletRequest httpServletRequest) {
        ThrowUtils.throwIf(request == null, ErrorCode.PARAMS_ERROR);
        UserInformationVO vo = userService.userUpdateProfile(request, httpServletRequest);
        return ResultUtils.success(vo);
    }

    /**
     * 用户修改密码（需通过邮件进行验证码确认本人）
     *
     * @param request             更新密码请求
     * @param httpServletRequest 请求
     * @return 是否更新成功
     */
    @PutMapping("/update/password")
    public BaseResponse<Boolean> userUpdatePassword(@RequestBody UserUpdatePasswordRequest request,
                                                   HttpServletRequest httpServletRequest) {
        ThrowUtils.throwIf(request == null, ErrorCode.PARAMS_ERROR);
        Boolean result = userService.userUpdatePassword(request, httpServletRequest);
        return ResultUtils.success(result);
    }

    /**
     * 找回密码（未登录状态，通过邮箱验证码重置密码）
     *
     * @param request 找回密码请求
     * @return 是否重置成功
     */
    @PutMapping("/forget/password")
    public BaseResponse<Boolean> userForgetPassword(@RequestBody UserForgetPasswordRequest request) {
        ThrowUtils.throwIf(request == null, ErrorCode.PARAMS_ERROR);
        Boolean result = userService.userForgetPassword(request);
        return ResultUtils.success(result);
    }

    /**
     * 发送修改密码验证码（邮箱从 Session 自动获取，无需前端传参）
     */
    @PostMapping("/sendCode/changePassword")
    public BaseResponse<Boolean> sendChangePasswordCode(HttpServletRequest httpServletRequest) {
        userService.sendChangePasswordCode(httpServletRequest);
        return ResultUtils.success(true);
    }



    // 管理员相关逻辑

    /**
     * 管理员创建用户
     */
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> addUser(@RequestBody UserAddRequest userAddRequest){
        ThrowUtils.throwIf(userAddRequest == null, ErrorCode.PARAMS_ERROR);
        User user = new User();
        BeanUtils.copyProperties(userAddRequest, user);
        //默认密码 12345678
        final String DEFAULT_PASSWORD = "12345678";
        String encryptPassword = PasswordUtils.encryptPassword(DEFAULT_PASSWORD);
        user.setPassword(encryptPassword);
        boolean result = userService.save(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(user.getId());
    }

}
