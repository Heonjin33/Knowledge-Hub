package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户信息表
 * @TableName user
 */
@TableName(value ="user")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User implements Serializable {
    /**
     * 用户唯一标识（主键自增）
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户账号（唯一）
     */
    private String account;

    /**
     * 用户密码（加密存储）
     */
    private String password;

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
     * 邮箱是否已验证：0-未验证 1-已验证
     */
    private Integer emailVerified;

    /**
     * 用户头像URL
     */
    private String avatar;

    /**
     * 性别：0-未知 1-男 2-女
     */
    private Integer gender;

    /**
     * 账号状态：0-禁用 1-正常
     */
    private Integer status;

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

    /**
     * 逻辑删除：0-未删除 1-已删除
     */
    @TableLogic
    private Integer is_delete;

    /**
     * 创建时间
     */
    private LocalDateTime create_time;

    /**
     * 更新时间
     */
    private LocalDateTime update_time;
}