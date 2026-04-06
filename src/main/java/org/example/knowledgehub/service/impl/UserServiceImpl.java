package org.example.knowledgehub.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.user.UserQueryRequest;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.enums.UserRoleEnum;
import org.example.knowledgehub.model.vo.user.LoginUserVO;
import org.example.knowledgehub.model.vo.user.UserVO;
import org.example.knowledgehub.service.UserService;
import org.example.knowledgehub.mapper.UserMapper;
import org.example.knowledgehub.utils.PasswordUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.example.knowledgehub.constant.UserConstant.USER_LOGIN_STATE;
import static org.example.knowledgehub.utils.PasswordUtils.checkPasswordRegistering;

/**
* @author AnHyeonjin
*/
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    /**
     * 用户注册
     * @param account   用户账号
     * @param password  用户密码
     * @param checkedPassword   确认密码
     * @return  新用户 id
     */
    @Override
    public long userRegister(String account, String password, String checkedPassword) {
        if(StrUtil.hasBlank(account, password, checkedPassword)){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名或密码不能为空");
        }
        if(account.length() < 4){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名过短");
        }
        // 校验密码合法性
        checkPasswordRegistering(password, checkedPassword);
        // 检查用户名是否存在
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("account", account);
        Long count = this.baseMapper.selectCount(queryWrapper);
        if(count > 0){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "该用户名已存在");
        }
        //密码加密
        String encryptPassword = PasswordUtils.encryptPassword(password);
        // 插入数据
        User user = User.builder()
                        .account(account)
                        .password(encryptPassword)
                        .nickname("知友" + RandomUtil.randomNumbers(5))
                        .role(UserRoleEnum.USER.getValue())
                        .build();
        boolean result = this.save(user);
        if(!result){
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "注册失败，请重试！");
        }
        return user.getId();
    }

    /**
     * 获取当前登录用户
     */
    @Override
    public User getLoginUser(HttpServletRequest httpServletRequest) {
        //先判断是否已经登录
        Object userObj = httpServletRequest.getSession().getAttribute(USER_LOGIN_STATE);
        User currentUser = (User) userObj;
        if(currentUser == null || currentUser.getId() == null){
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        // 从数据库中查询
        long userId = currentUser.getId();
        currentUser = this.getById(userId);
        if(currentUser == null){
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        return currentUser;
    }

    /**
     * 用户注销
     */
    @Override
    public boolean userLogout(HttpServletRequest httpServletRequest) {
        // 判断是否已经登录
        Object userObj = httpServletRequest.getSession().getAttribute(USER_LOGIN_STATE);
        if(userObj == null){
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "未登录");
        }
        // 移除登录状态
        httpServletRequest.getSession().removeAttribute(USER_LOGIN_STATE);
        return true;
    }

    /**
     *
     * @param account 用户账户
     * @param password 密码
     * @param httpServletRequest 请求
     * @return 返回脱敏后的用户信息
     */
    @Override
    public LoginUserVO userLogin(String account, String password, HttpServletRequest httpServletRequest) {
        // 校验信息
        ThrowUtils.throwIf(httpServletRequest == null, ErrorCode.PARAMS_ERROR);
        if(StrUtil.hasBlank(account, password)){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名或密码不能为空");
        }
        if(account.length() < 4 || password.length() < 6){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名或密码错误");
        }
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("account", account);
        User user = this.baseMapper.selectOne(queryWrapper);
        if(user == null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名或密码错误");
        }
        if(!PasswordUtils.checkPassword(password, user.getPassword())){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名或密码错误");
        }
        // 记录用户状态
        httpServletRequest.getSession().setAttribute(USER_LOGIN_STATE, user);
        return this.getLoginUserVO(user);
    }

    /**
     * 返回脱敏信息
     * @param user 用户
     * @return 脱敏后数据
     */
    @Override
    public LoginUserVO getLoginUserVO(User user) {
        if(user == null){
            return null;
        }
        LoginUserVO loginUserVO = new LoginUserVO();
        BeanUtils.copyProperties(user, loginUserVO);
        return loginUserVO;
    }

    /**
     * 获取脱敏后单个用户信息
     */
    @Override
    public UserVO getUserVO(User user) {
        if(user == null){
            return null;
        }
        UserVO userVO = new UserVO();
        BeanUtils.copyProperties(user, userVO);
        return userVO;
    }

    /**
     * 获取脱敏后用户列表
     */
    @Override
    public List<UserVO> getUserVOList(List<User> userList) {
        if(CollUtil.isEmpty(userList)){
            return new ArrayList<>();
        }
        return userList.stream().map(this::getUserVO).collect(Collectors.toList());
    }

    /**
     * 构造 QueryWrapper 对象
     */
    @Override
    public QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest) {
        if(userQueryRequest == null){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数为空");
        }
        Long id = userQueryRequest.getId();
        String nickname = userQueryRequest.getNickname();
        String role = userQueryRequest.getRole();
        String account = userQueryRequest.getAccount();
        String sortField = userQueryRequest.getSortField();
        String sortOrder = userQueryRequest.getSortOrder();

        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(ObjUtil.isNotEmpty(id), "id", id)
                .eq(StrUtil.isNotEmpty(role), "role", role)
                .like(StrUtil.isNotEmpty(nickname), "nickname", nickname)
                .like(StrUtil.isNotEmpty(account), "account", account)
                .orderBy(StrUtil.isNotEmpty(sortOrder), sortOrder.equals("ascend"), sortField);
        return queryWrapper;
    }



}




