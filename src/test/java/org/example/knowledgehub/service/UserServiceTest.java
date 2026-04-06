package org.example.knowledgehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import jakarta.annotation.Resource;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.model.dto.user.UserQueryRequest;
import org.example.knowledgehub.model.entity.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {
    @Resource
    private UserService userService;
    @Test
    void getQueryWrapper() {
        UserQueryRequest userQueryRequest = new UserQueryRequest();
        userQueryRequest.setId(121423L);
        userQueryRequest.setNickname("hello");
        userQueryRequest.setAccount("234213dlskjg;rl");
        userQueryRequest.setRole(UserConstant.ADMIN_ROLE);
        userQueryRequest.setSortField("id");

        QueryWrapper<User> queryWrapper = userService.getQueryWrapper(userQueryRequest);


    }
}