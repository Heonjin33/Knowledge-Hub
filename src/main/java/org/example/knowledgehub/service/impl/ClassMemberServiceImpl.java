package org.example.knowledgehub.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.example.knowledgehub.mapper.ClassMemberMapper;
import org.example.knowledgehub.model.entity.ClassMember;
import org.example.knowledgehub.service.ClassMemberService;
import org.springframework.stereotype.Service;

/**
 * 班级成员通用服务实现。
 * 当前无额外业务方法，复杂成员操作集中在 ClassroomServiceImpl 中保持事务一致性。
 */
@Service
public class ClassMemberServiceImpl extends ServiceImpl<ClassMemberMapper, ClassMember> implements ClassMemberService {
}
