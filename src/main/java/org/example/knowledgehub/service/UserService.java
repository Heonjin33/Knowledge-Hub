package org.example.knowledgehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.model.dto.user.UserQueryRequest;
import org.example.knowledgehub.model.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;
import org.example.knowledgehub.model.vo.user.LoginUserVO;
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
     * @return  新用户 id
     */
    long userRegister(String account, String password, String checkedPassword);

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
     *
     * @param account 用户账户
     * @param password 密码
     * @param httpServletRequest 请求
     * @return 返回脱敏后的用户信息
     */
    LoginUserVO userLogin(String account, String password, HttpServletRequest httpServletRequest);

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
}
