package org.example.knowledgehub.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.EmailVerificationMapper;
import org.example.knowledgehub.model.dto.user.UserQueryRequest;
import org.example.knowledgehub.model.entity.EmailVerification;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.enums.UserRoleEnum;
import org.example.knowledgehub.model.vo.user.LoginUserVO;
import org.example.knowledgehub.model.vo.user.UserVO;
import org.example.knowledgehub.service.EmailService;
import org.example.knowledgehub.service.UserService;
import org.example.knowledgehub.mapper.UserMapper;
import org.example.knowledgehub.utils.PasswordUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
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

    @Resource
    private EmailService emailService;

    @Resource
    private EmailVerificationMapper emailVerificationMapper;

    /** 验证码有效期：10分钟 */
    private static final int CODE_EXPIRE_MINUTES = 10;
    /** 同一邮箱发送间隔：60秒 */
    private static final int CODE_SEND_INTERVAL_SECONDS = 60;

    /**
     * 发送邮箱验证码
     */
    @Override
    public void sendEmailCode(String email, String type) {
        // 参数校验
        if (StrUtil.isBlank(email)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "邮箱不能为空");
        }
        // 邮箱格式校验（简单版）
        if (!email.matches("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")) {
            throw new BusinessException(ErrorCode.EMAIL_FORMAT_ERROR);
        }
        if (StrUtil.isBlank(type)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "验证码类型不能为空");
        }

        // 业务校验：注册场景邮箱不能已被注册
        if ("register".equals(type)) {
            QueryWrapper<User> emailCheck = new QueryWrapper<>();
            emailCheck.eq("email", email);
            Long count = this.baseMapper.selectCount(emailCheck);
            if (count > 0) {
                throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
            }
        }

        // 频率限制：查询最近一条记录，距上次发送是否在60秒内
        QueryWrapper<EmailVerification> lastCodeQuery = new QueryWrapper<>();
        lastCodeQuery.eq("email", email)
                     .eq("type", type)
                     .eq("is_delete", 0)
                     .orderByDesc("create_time")
                     .last("LIMIT 1");
        EmailVerification lastRecord = emailVerificationMapper.selectOne(lastCodeQuery);
        if (lastRecord != null) {
            long secondsSinceLastSend = java.time.Duration.between(
                    lastRecord.getCreateTime(), LocalDateTime.now()).getSeconds();
            if (secondsSinceLastSend < CODE_SEND_INTERVAL_SECONDS) {
                throw new BusinessException(ErrorCode.EMAIL_CODE_SEND_TOO_FREQUENT);
            }
        }

        // 生成6位数字验证码
        String code = RandomUtil.randomNumbers(6);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireTime = now.plusMinutes(CODE_EXPIRE_MINUTES);

        // 写入数据库
        EmailVerification verification = EmailVerification.builder()
                .email(email)
                .code(code)
                .type(type)
                .status(0) // 未使用
                .expireTime(expireTime)
                .createTime(now)
                .updateTime(now)
                .isDelete(0)
                .build();
        emailVerificationMapper.insert(verification);

        // 发送邮件
        String subject = "【知识库Hub】邮箱验证码";
        String content = buildEmailContent(code);
        try {
            emailService.sendVerificationEmail(email, code, subject, content);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.EMAIL_SEND_FAILED);
        }
    }

    /**
     * 编辑邮件内容
     * @param code 验证码
     * @return 返回邮件内容
     */
    private String buildEmailContent(String code) {
        return "您的邮箱验证码为：" + code + "\n" +
               "该验证码在 10 分钟内有效，请勿告知他人。\n\n" +
               "如果您未发起此请求，请忽略此邮件。";
    }

    /**
     * 校验邮箱验证码
     */
    @Override
    public boolean verifyEmailCode(String email, String code, String type) {
        if (StrUtil.isBlank(email) || StrUtil.isBlank(code)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "邮箱或验证码不能为空");
        }

        // 查询最新一条未使用的验证码记录
        QueryWrapper<EmailVerification> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("email", email)
                    .eq("type", type)
                    .eq("is_delete", 0)
                    .orderByDesc("create_time")
                    .last("LIMIT 1");
        EmailVerification record = emailVerificationMapper.selectOne(queryWrapper);

        if (record == null) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_EXPIRED);
        }
        if (record.getStatus() == 1) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_USED);
        }
        if (record.getStatus() == 2 || LocalDateTime.now().isAfter(record.getExpireTime())) {
            // 标记为过期
            record.setStatus(2);
            emailVerificationMapper.updateById(record);
            throw new BusinessException(ErrorCode.EMAIL_CODE_EXPIRED);
        }
        if (!record.getCode().equals(code)) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_ERROR);
        }

        // 标记为已使用
        record.setStatus(1);
        record.setUpdateTime(LocalDateTime.now());
        emailVerificationMapper.updateById(record);
        return true;
    }

    /**
     * 用户注册
     * @param account   用户账号
     * @param password  用户密码
     * @param checkedPassword   确认密码
     * @param email     邮箱
     * @param code      验证码
     * @return  新用户 id
     */
    @Override
    public long userRegister(String account, String password, String checkedPassword,
                             String email, String code) {
        if (StrUtil.hasBlank(account, password, checkedPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名或密码不能为空");
        }
        if (StrUtil.isBlank(email) || StrUtil.isBlank(code)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "邮箱或验证码不能为空");
        }
        if (account.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名过短");
        }
        // 校验密码合法性
        checkPasswordRegistering(password, checkedPassword);
        // 校验邮箱格式
        if (!email.matches("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")) {
            throw new BusinessException(ErrorCode.EMAIL_FORMAT_ERROR);
        }
        // 检查用户名是否存在
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("account", account);
        Long count = this.baseMapper.selectCount(queryWrapper);
        if (count > 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "该用户名已存在");
        }
        // 检查邮箱是否已被注册
        QueryWrapper<User> emailCheck = new QueryWrapper<>();
        emailCheck.eq("email", email);
        Long emailCount = this.baseMapper.selectCount(emailCheck);
        if (emailCount > 0) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        // 校验验证码
        verifyEmailCode(email, code, "register");

        // 密码加密
        String encryptPassword = PasswordUtils.encryptPassword(password);
        // 插入数据
        User user = User.builder()
                .account(account)
                .password(encryptPassword)
                .nickname("知友" + RandomUtil.randomNumbers(5))
                .email(email)
                .emailVerified(1) // 注册时邮箱已验证
                .role(UserRoleEnum.USER.getValue())
                .build();
        boolean result = this.save(user);
        if (!result) {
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
     * 邮箱 + 验证码登录
     * @param email     邮箱
     * @param code      验证码
     * @param httpServletRequest 请求
     * @return 脱敏后的用户信息
     */
    @Override
    public LoginUserVO userLoginByEmail(String email, String code, HttpServletRequest httpServletRequest) {
        ThrowUtils.throwIf(httpServletRequest == null, ErrorCode.PARAMS_ERROR);
        if (StrUtil.isBlank(email) || StrUtil.isBlank(code)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "邮箱或验证码不能为空");
        }
        // 校验邮箱格式
        if (!email.matches("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")) {
            throw new BusinessException(ErrorCode.EMAIL_FORMAT_ERROR);
        }
        // 查询该邮箱是否已注册
        QueryWrapper<User> emailQuery = new QueryWrapper<>();
        emailQuery.eq("email", email);
        User user = this.baseMapper.selectOne(emailQuery);
        if (user == null) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_FOUND);
        }
        // 校验验证码
        verifyEmailCode(email, code, "login");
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




