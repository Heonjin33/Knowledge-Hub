package org.example.knowledgehub.controller;

import cn.hutool.core.io.FileUtil;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.service.UserService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.example.knowledgehub.constant.UserConstant.USER_LOGIN_STATE;

/**
 * 文件上传控制器（头像上传至腾讯云 COS）
 */
@RestController
@RequestMapping("/file")
public class FileUploadController {

    @Resource
    private com.qcloud.cos.COSClient cosClient;

    @Resource
    private org.example.knowledgehub.config.CosConfig cosConfig;

    @Resource
    private UserService userService;

    /** 允许上传的头像格式 */
    private static final List<String> ALLOWED_AVATAR_SUFFIXES = Arrays.asList("jpg", "jpeg", "png", "webp");
    /** 头像最大大小：2MB */
    private static final long MAX_AVATAR_SIZE = 2 * 1024 * 1024;
    /** 头像存储路径前缀 */
    private static final String AVATAR_PATH_PREFIX = "avatar/";

    /**
     * 上传用户头像到腾讯云 COS
     *
     * @param file               上传的文件
     * @param httpServletRequest 请求（用于获取当前登录用户）
     * @return 头像的 COS 访问 URL
     */
    @PostMapping("/upload/avatar")
    public BaseResponse<String> uploadAvatar(MultipartFile file, HttpServletRequest httpServletRequest) {
        // 1. 登录校验
        User loginUser = getLoginUser(httpServletRequest);

        // 2. 文件非空校验
        ThrowUtils.throwIf(file == null || file.isEmpty(), ErrorCode.PARAMS_ERROR, "上传文件不能为空");

        // 3. 文件大小校验
        long fileSize = file.getSize();
        ThrowUtils.throwIf(fileSize > MAX_AVATAR_SIZE, ErrorCode.PARAMS_ERROR, "头像大小不能超过 2MB");

        // 4. 文件后缀校验
        String originalFilename = file.getOriginalFilename();
        String suffix = FileUtil.extName(originalFilename);
        ThrowUtils.throwIf(suffix == null || !ALLOWED_AVATAR_SUFFIXES.contains(suffix.toLowerCase()),
                ErrorCode.PARAMS_ERROR, "头像格式仅支持：jpg、jpeg、png、webp");

        // 5. 构造 COS 存储路径，格式：avatar/{userId}/{yyyyMMddHHmmss}_{uuid}.{suffix}
        String dateStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String uuid = UUID.randomUUID().toString();
        String cosKey = AVATAR_PATH_PREFIX + loginUser.getId() + "/" + dateStr + "_" + uuid + "." + suffix;

        // 6. 上传至 COS
        try {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentType(file.getContentType());
            PutObjectRequest putObjectRequest = new PutObjectRequest(
                    cosConfig.getBucket(), cosKey, file.getInputStream(), metadata);
            cosClient.putObject(putObjectRequest);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "头像上传失败，请稍后重试");
        }

        // 7. 拼接访问 URL
        String avatarUrl = cosConfig.getHost() + "/" + cosKey;

        // 8. 更新用户头像字段
        User updateUser = new User();
        updateUser.setId(loginUser.getId());
        updateUser.setAvatar(avatarUrl);
        boolean updated = userService.updateById(updateUser);
        ThrowUtils.throwIf(!updated, ErrorCode.OPERATION_ERROR, "头像更新失败，请稍后重试");

        return ResultUtils.success(avatarUrl);
    }

    /**
     * 获取当前登录用户
     */
    private User getLoginUser(HttpServletRequest httpServletRequest) {
        Object userObj = httpServletRequest.getSession().getAttribute(USER_LOGIN_STATE);
        User currentUser = (User) userObj;
        if (currentUser == null || currentUser.getId() == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        User user = userService.getById(currentUser.getId());
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        return user;
    }
}
