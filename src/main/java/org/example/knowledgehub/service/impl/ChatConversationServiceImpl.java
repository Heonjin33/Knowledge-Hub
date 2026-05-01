package org.example.knowledgehub.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.mapper.ChatConversationMapper;
import org.example.knowledgehub.model.entity.ChatConversation;
import org.example.knowledgehub.model.entity.ChatMessage;
import org.example.knowledgehub.model.entity.TitleResult;
import org.example.knowledgehub.model.enums.ChatMessageTypeEnum;
import org.example.knowledgehub.service.ChatConversationService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.AiChatGeneratorFacade;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.service.ChatMessageService;
import org.example.knowledgehub.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.util.List;


@Service
@Slf4j
public class ChatConversationServiceImpl extends ServiceImpl<ChatConversationMapper, ChatConversation>
        implements ChatConversationService {

    /**
     * 调用 AI 聊天服务的唯一入口（所有的AI聊天服务都写到这个门面类中）
     */
    @Resource
    private AiChatGeneratorFacade aiChatGeneratorFacade;

    @Resource
    private ChatMessageService chatMessageService;


    /**
     * 创建会话
     * @param userMessage 用户初始提示词
     * @param loginUser 当前登录用户
     * @return 返回会话id
     */
    @Override
    public Long createConversation(String userMessage, User loginUser){
        // 1. 校验参数
        ThrowUtils.throwIf(StrUtil.isBlank(userMessage), ErrorCode.PARAMS_ERROR, "初始提示词不可为空");
        // 构造入库对象
        ChatConversation chatConversation = new ChatConversation();
        chatConversation.setInitPrompt(userMessage);
        chatConversation.setUserId(loginUser.getId());
        // 会话名称通过AI模型对用户初始提示词进行概括总结
        TitleResult titleResult = aiChatGeneratorFacade.getConversationTitle(chatConversation.getInitPrompt());
        chatConversation.setTitle(titleResult.getTitle());
        // 创建会话使用token数量
        chatConversation.setTokenUsage(titleResult.getTokenUsage());
        // 插入数据库
        boolean result = this.save(chatConversation);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "会话创建失败");
        Long chatConversationId = chatConversation.getId();
        log.info("会话创建成功，ID: {}", chatConversationId);
        return chatConversationId;
    }

    /**
     * 与AI进行对话
     * @param conversationId 会话ID
     * @param userMessage 用户提示词
     * @param loginUser 当前登录用户
     * @return 流式输出
     */
    @Override
    public Flux<String> chatWithAi(Long conversationId, String userMessage, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR, "用户未登录");
        ThrowUtils.throwIf(StrUtil.isBlank(userMessage), ErrorCode.PARAMS_ERROR, "用户消息不能为空");
        // 如果会话ID为空，则创建会话
        if(conversationId == null){
            conversationId = this.createConversation(userMessage, loginUser);
        }
        //查询会话信息
        ChatConversation chatConversation = this.getById(conversationId);
        ThrowUtils.throwIf(chatConversation == null, ErrorCode.NOT_FOUND_ERROR, "会话不存在");
        //验证用户是否有权限访问该会话，仅本人可以继续聊天
        if(!chatConversation.getUserId().equals(loginUser.getId())){
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限访问该会话");
        }
        //添加用户提示词到对话历史中
        chatMessageService.addChatMessage(conversationId, loginUser.getId(), userMessage, ChatMessageTypeEnum.USER.getValue());
        //调用AI生成回答内容(在门面类的generateChat中将AI的消息保存到数据库中)
        return aiChatGeneratorFacade.generateChat(userMessage, conversationId, loginUser.getId());
    }

    /**
     * 删除会话
     * @param conversationId 会话ID
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteConversationById(Long conversationId){
        ThrowUtils.throwIf(conversationId == null || conversationId < 0, ErrorCode.PARAMS_ERROR, "会话ID不能为空");
        // 删除会话
        QueryWrapper<ChatConversation> conversationQueryWrapper = new QueryWrapper<>();
        conversationQueryWrapper.eq("id", conversationId);
        boolean conversationResult = this.remove(conversationQueryWrapper);
        ThrowUtils.throwIf(!conversationResult, ErrorCode.OPERATION_ERROR, "会话删除失败");
        // 如果会话删除成功，对应的聊天内容也需要删除
        QueryWrapper<ChatMessage> messageQueryWrapper = new QueryWrapper<>();
        messageQueryWrapper.eq("conversation_id", conversationId);
        boolean messageResult = chatMessageService.remove(messageQueryWrapper);
        ThrowUtils.throwIf(!messageResult, ErrorCode.OPERATION_ERROR, "聊天内容删除失败");
        return true;
    }

    /**
     * 重命名会话
     * @param conversationId 会话ID
     * @param title 新标题
     * @param loginUser 当前登录用户
     * @return 是否重命名成功
     */
    @Override
    public boolean renameConversation(Long conversationId, String title, User loginUser) {
        ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR, "用户未登录");
        ThrowUtils.throwIf(conversationId == null || conversationId < 0, ErrorCode.PARAMS_ERROR, "会话ID不能为空");
        ThrowUtils.throwIf(StrUtil.isBlank(title), ErrorCode.PARAMS_ERROR, "会话标题不能为空");
        String trimmedTitle = title.trim();
        ThrowUtils.throwIf(trimmedTitle.length() > 50, ErrorCode.PARAMS_ERROR, "会话标题不能超过50个字符");

        ChatConversation chatConversation = this.getById(conversationId);
        ThrowUtils.throwIf(chatConversation == null
                        || Integer.valueOf(1).equals(chatConversation.getIsDelete())
                        || Integer.valueOf(0).equals(chatConversation.getStatus()),
                ErrorCode.NOT_FOUND_ERROR, "会话不存在");
        if (!chatConversation.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限重命名该会话");
        }

        ChatConversation updateConversation = new ChatConversation();
        updateConversation.setId(conversationId);
        updateConversation.setTitle(trimmedTitle);
        boolean result = this.updateById(updateConversation);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "会话重命名失败");
        return true;
    }

    /**
     * 查询当前用户的会话列表
     * @param loginUser 当前登录用户
     * @return 会话列表
     */
    @Override
    public List<ChatConversation> listConversationByUser(User loginUser) {
        ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NOT_LOGIN_ERROR, "用户未登录");
        QueryWrapper<ChatConversation> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", loginUser.getId())
                .eq("status", 1)
                .eq("is_delete", 0)
                .orderByDesc("update_time");
        return this.list(queryWrapper);
    }
}
