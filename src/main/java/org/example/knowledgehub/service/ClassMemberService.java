package org.example.knowledgehub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import org.example.knowledgehub.model.entity.ClassMember;

/**
 * 班级成员通用服务接口。
 * 暂时继承 MyBatis-Plus IService，便于后续扩展成员相关业务。
 */
public interface ClassMemberService extends IService<ClassMember> {
}
