package org.example.knowledgehub.model.vo.user;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserInformationVO {
    /**
     * 用户账号（唯一）
     */
    private String account;

    /**
     * 用户昵称
     */
    private String nickname;

    /**
     * 手机号（11位，唯一）
     */
    private String phone;

    /**
     * 邮箱（唯一）
     */
    private String email;

    /**
     * 用户头像URL
     */
    private String avatar;

    /**
     * 性别：0-未知 1-男 2-女
     */
    private Integer gender;

    /**
     * 用户角色：User-普通用户 VIP-VIP用户 ADMIN-管理员
     */
    private String role;

    /**
     * VIP开通时间（仅VIP用户有效）
     */
    private LocalDateTime vip_open_time;

    /**
     * VIP过期时间（仅VIP用户有效）
     */
    private LocalDateTime vip_expire_time;

    /**
     * VIP等级（仅VIP用户有效）
     */
    private Integer vip_level;

    private static final long serialVersionUID = 1L;
}
