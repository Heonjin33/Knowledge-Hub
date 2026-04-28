package org.example.knowledgehub.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.example.knowledgehub.mapper.ChatConversationMapper;
import org.example.knowledgehub.model.entity.ChatConversation;
import org.example.knowledgehub.model.entity.TitleResult;
import org.example.knowledgehub.service.ChatConversationService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.AiChatGeneratorFacade;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.ai.ChatRequest;
import org.example.knowledgehub.model.entity.User;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import static org.example.knowledgehub.constant.UserConstant.USER_LOGIN_STATE;


@Service
@Slf4j
public class ChatConversationServiceImpl extends ServiceImpl<ChatConversationMapper, ChatConversation>
        implements ChatConversationService {

    /**
     * 调用 AI 聊天服务的唯一入口（所有的AI聊天服务都写到这个门面类中）
     */
    @Resource
    private AiChatGeneratorFacade aiChatGeneratorFacade;


    /**
     * 创建会话
     * @param chatRequest 聊天dto
     * @param request 请求
     * @return 返回会话id
     */
    @Override
    public Long createConversation(ChatRequest chatRequest, HttpServletRequest request){
        // 1. 校验参数
        String initPrompt = chatRequest.getInitPrompt();
        ThrowUtils.throwIf(StrUtil.isBlank(initPrompt), ErrorCode.PARAMS_ERROR, "初始提示词不可为空");
        Object userObj = request.getSession().getAttribute(USER_LOGIN_STATE);
        User currentUser = (User) userObj;
        ThrowUtils.throwIf(currentUser == null || currentUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR, "未登录");
        // 构造入库对象
        ChatConversation chatConversation = new ChatConversation();
        BeanUtils.copyProperties(chatRequest, chatConversation);
        chatConversation.setUserId(currentUser.getId());
        // 会话名称通过AI模型对用户初始提示词进行概括总结
        TitleResult titleResult = aiChatGeneratorFacade.getConversationTitle(chatConversation.getInitPrompt());
        chatConversation.setTitle(titleResult.getTitle());
        // 创建会话使用token数量
        chatConversation.setTokenUsage(titleResult.getTokenUsage());
        chatConversation.setMessageCount(1);
        // 插入数据库
        boolean result = this.save(chatConversation);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "会话创建失败");
        Long chatConversationId = chatConversation.getId();
        log.info("会话创建成功，ID: {}", chatConversationId);
        return chatConversationId;
    }
}
