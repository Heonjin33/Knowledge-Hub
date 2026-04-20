package org.example.knowledgehub.controller;

import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.email.SendCodeRequest;
import org.example.knowledgehub.service.UserService;
import org.springframework.web.bind.annotation.*;

/**
 * 邮箱控制器 - 处理邮箱验证码发送
 */
@RestController
@RequestMapping("/email")
public class EmailController {

    @Resource
    private UserService userService;

    /**
     * 发送邮箱验证码
     */
    @PostMapping("/sendCode")
    public BaseResponse<Boolean> sendCode(@RequestBody SendCodeRequest sendCodeRequest) {
        ThrowUtils.throwIf(sendCodeRequest == null, ErrorCode.PARAMS_ERROR);
        String email = sendCodeRequest.getEmail();
        String type = sendCodeRequest.getType();
        ThrowUtils.throwIf(
                StrUtil.isBlank(email) || StrUtil.isBlank(type),
                ErrorCode.PARAMS_ERROR, "邮箱和类型不能为空");
        userService.sendEmailCode(email, type);
        return ResultUtils.success(true);
    }
}
