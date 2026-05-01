package org.example.knowledgehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.model.dto.user.UserForgetPasswordRequest;
import org.example.knowledgehub.model.dto.user.UserQueryRequest;
import org.example.knowledgehub.model.dto.user.UserUpdatePasswordRequest;
import org.example.knowledgehub.model.dto.user.UserUpdateProfileRequest;
import org.example.knowledgehub.model.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;
import org.example.knowledgehub.model.vo.user.LoginUserVO;
import org.example.knowledgehub.model.vo.user.UserInformationVO;
import org.example.knowledgehub.model.vo.user.UserVO;
import java.util.List;

/**
* @author AnHyeonjin
*/
public interface UserService extends IService<User> {

    // ===================各类用户业务===================

    /**
     * 用户注册
     * @param account   用户账号
     * @param password  用户密码
     * @param checkedPassword   确认密码
     * @param email     邮箱
     * @param code      验证码
     * @return  新用户 id
     */
    long userRegister(String account, String password, String checkedPassword, String email, String code);

    /**
     * 发送邮箱验证码
     * @param email  目标邮箱
     * @param type   验证码类型：register / login / bind / changePassword
     */
    void sendEmailCode(String email, String type);

    /**
     * 校验邮箱验证码
     * @param email  邮箱
     * @param code   验证码
     * @param type   类型
     * @return  验证通过返回 true
     */
    boolean verifyEmailCode(String email, String code, String type);

    /**
     * 账号 + 密码登录
     * @param account   用户账号
     * @param password  密码
     * @param httpServletRequest 请求
     * @return 脱敏后的用户信息
     */
    LoginUserVO userLogin(String account, String password, HttpServletRequest httpServletRequest);

    /**
     * 邮箱 + 验证码登录
     * @param email     邮箱
     * @param code      验证码
     * @param httpServletRequest 请求
     * @return 脱敏后的用户信息
     */
    LoginUserVO userLoginByEmail(String email, String code, HttpServletRequest httpServletRequest);

    /**
     * 获取当前登录用户
     */
    User getLoginUser(HttpServletRequest httpServletRequest);

    /**
     * 用户注销
     */
    boolean userLogout(HttpServletRequest httpServletRequest);

    // ===================各类用户数据脱敏===================

    /**
     * 返回脱敏信息
     * @param user 用户
     * @return 脱敏后数据
     */
    LoginUserVO getLoginUserVO(User user);

    /**
     * 获取脱敏后单个用户信息
     */
    UserVO getUserVO(User user);

    /**
     * 获取脱敏后用户列表
     */
    List<UserVO> getUserVOList(List<User> userList);

    /**
     * 构造 QueryWrapper 对象
     */
    QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest);

    /**
     * 获取当前登录用户的完整个人信息（用于回填修改页面）
     *
     * @param httpServletRequest 请求
     * @return 脱敏后的用户完整信息
     */
    UserInformationVO getUserProfile(HttpServletRequest httpServletRequest);

    /**
     * 更新用户个人信息（昵称 / 手机号 / 性别，不含头像与密码）
     *
     * @param request           更新请求（不含 id，id 从当前登录态获取）
     * @param httpServletRequest 请求
     * @return 脱敏后的用户完整信息
     */
    UserInformationVO userUpdateProfile(UserUpdateProfileRequest request, HttpServletRequest httpServletRequest);

    /**
     * 用户修改密码（需通过邮件进行验证码确认本人）
     * @param request dto
     * @param httpServletRequest 请求
     * @return 是否更新成功
     */
    Boolean userUpdatePassword(UserUpdatePasswordRequest request, HttpServletRequest httpServletRequest);

    /**
     * 找回密码（未登录状态，通过邮箱验证码重置密码）
     * @param request dto
     * @return 是否重置成功
     */
    Boolean userForgetPassword(UserForgetPasswordRequest request);

    /**
     * 发送修改密码验证码（从 Session 获取当前用户邮箱，无需前端传参）
     *
     * @param httpServletRequest 请求
     */
    void sendChangePasswordCode(HttpServletRequest httpServletRequest);
}
