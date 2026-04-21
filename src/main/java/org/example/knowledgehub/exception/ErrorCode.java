package org.example.knowledgehub.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {

    SUCCESS(0, "ok"),
    PARAMS_ERROR(40000, "请求参数错误"),
    NOT_LOGIN_ERROR(40100, "未登录"),
    NO_AUTH_ERROR(40101, "无权限"),
    NOT_FOUND_ERROR(40400, "请求数据不存在"),
    FORBIDDEN_ERROR(40300, "禁止访问"),
    SYSTEM_ERROR(50000, "系统内部异常"),
    OPERATION_ERROR(50001, "操作失败"),

    // 邮箱验证相关
    EMAIL_FORMAT_ERROR(40010, "邮箱格式错误"),
    EMAIL_ALREADY_EXISTS(40011, "该邮箱已被注册"),
    EMAIL_NOT_FOUND(40012, "该邮箱未注册"),
    EMAIL_CODE_SEND_TOO_FREQUENT(40013, "验证码发送过于频繁，请稍后再试"),
    EMAIL_CODE_EXPIRED(40014, "验证码已过期，请重新获取"),
    EMAIL_CODE_ERROR(40015, "验证码错误"),
    EMAIL_CODE_USED(40016, "验证码已被使用"),
    EMAIL_SEND_FAILED(50010, "邮件发送失败，请稍后重试"),

    // 文件上传相关
    FILE_UPLOAD_ERROR(50020, "文件上传失败，请稍后重试"),
    FILE_TYPE_NOT_ALLOWED(40020, "不支持的文件格式"),
    FILE_SIZE_EXCEED(40021, "文件大小超出限制");

    /**
     * 状态码
     */
    private final int code;

    /**
     * 信息
     */
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

}
