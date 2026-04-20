package org.example.knowledgehub.mapper;

import org.example.knowledgehub.model.entity.EmailVerification;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 邮箱验证码Mapper
 */
@Mapper
public interface EmailVerificationMapper extends BaseMapper<EmailVerification> {
}
