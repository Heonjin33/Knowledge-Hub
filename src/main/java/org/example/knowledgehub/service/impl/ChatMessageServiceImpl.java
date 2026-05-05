package org.example.knowledgehub.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.ChatConversationMapper;
import org.example.knowledgehub.model.dto.ai.ChatHistoryQueryRequest;
import org.example.knowledgehub.model.entity.ChatConversation;
import org.example.knowledgehub.model.entity.ChatMessage;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.enums.ChatMessageTypeEnum;
import org.example.knowledgehub.service.ChatConversationService;
import org.example.knowledgehub.service.ChatMessageService;
import org.example.knowledgehub.mapper.ChatMessageMapper;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;


@Service
public class ChatMessageServiceImpl extends ServiceImpl<ChatMessageMapper, ChatMessage> implements ChatMessageService{

    @Resource
    private ChatConversationMapper chatConversationMapper;

    @Resource
    @Lazy
    private ChatConversationService chatConversationService;
    /**
     * 将聊天内容存入到数据库中
     * @param conversationId 会话ID
     * @param userId 用户ID
     * @param message 消息内容
     * @param messageType 消息类型
     * @return 是否成功保存
     */
    @Override
    @Transactional
    public Boolean addChatMessage(Long conversationId, Long userId, String message, String messageType) {
        return addChatMessage(conversationId, userId, message, messageType, null);
    }

    /**
     * 将聊天内容和引用文档存入数据库。
     * <p>
     * referenceDocs 对应 chat_message.reference_docs 字段，传入内容应为合法 JSON 数组字符串。
     * 没有引用时传 null，数据库字段保持为空，避免影响普通对话消息。
     *
     * @param conversationId 会话ID
     * @param userId 用户ID
     * @param message 消息内容
     * @param messageType 消息类型
     * @param referenceDocs RAG 引用文档 JSON 数组字符串
     * @return 是否成功保存
     */
    @Override
    @Transactional
    public Boolean addChatMessage(Long conversationId, Long userId, String message, String messageType, String referenceDocs) {
        ThrowUtils.throwIf(conversationId == null || conversationId < 0, ErrorCode.PARAMS_ERROR, "会话ID不为空");
        ThrowUtils.throwIf(userId == null || userId < 0, ErrorCode.PARAMS_ERROR, "用户ID不为空");
        ThrowUtils.throwIf(message == null, ErrorCode.PARAMS_ERROR, "消息内容不为空");
        ThrowUtils.throwIf(messageType == null, ErrorCode.PARAMS_ERROR, "消息类型不为空");

        ChatMessageTypeEnum type = ChatMessageTypeEnum.getEnumByValue(messageType);
        ThrowUtils.throwIf(type == null, ErrorCode.PARAMS_ERROR, "不支持的消息类型" + messageType);

        ChatMessage chatMessage = ChatMessage.builder()
                .conversationId(conversationId)
                .role(type.toString())
                .content(message)
                .userId(userId)
                .referenceDocs(referenceDocs)
                .build();
        boolean saved = this.save(chatMessage);

        // 如果AI消息成功添加到数据库中，更新数据库中 message_count 字段
        if(saved){
            chatConversationMapper.incrementMessageCount(conversationId);
        }
        return saved;
    }

    /**
     * 构造 QueryWrapper
     * @param chatHistoryQueryRequest 请求
     * @return 返回包装好的 QueryWrapper对象
     */
    @Override
    public QueryWrapper getQueryWrapper(ChatHistoryQueryRequest chatHistoryQueryRequest){
        QueryWrapper<ChatMessage> queryWrapper = new QueryWrapper<>();
        if(chatHistoryQueryRequest == null){
            return queryWrapper;
        }
        Long id = chatHistoryQueryRequest.getId();
        Long conversationId = chatHistoryQueryRequest.getConversationId();
        Long userId = chatHistoryQueryRequest.getUserId();
        String role = chatHistoryQueryRequest.getRole();
        String content = chatHistoryQueryRequest.getContent();
        LocalDateTime lastCreateTime = chatHistoryQueryRequest.getCreateTime();
        String sortField = chatHistoryQueryRequest.getSortField();
        String sortOrder = chatHistoryQueryRequest.getSortOrder();

        //拼接查询条件
        queryWrapper.eq(id != null,"id", id)
                .eq(StrUtil.isNotBlank(role),"role", role)
                .eq(conversationId != null,"conversation_id", conversationId)
                .eq(userId != null,"user_id", userId)
                .like(StrUtil.isNotBlank(content),"content", content);
        // 游标查询逻辑，只使用 createTime 作为游标
        if(lastCreateTime != null){
            queryWrapper.lt("create_time", lastCreateTime);
        }
        // 排序
        if(StrUtil.isNotBlank(sortField)){
            queryWrapper.orderBy(
                    StrUtil.isNotBlank(sortField),
                    "ascend".equals(sortOrder),
                    sortField
            );
        }else{
            // 默认按创建时间降序排列
            queryWrapper.orderByDesc("create_time");
        }
        return queryWrapper;
    }

    /**
     * 分页查询对话历史，渲染到前端
     * @param conversationId 会话ID
     * @param pageSize 分页大小
     * @param lastCreateTime 最后一个时间--游标
     * @param loginUser 当前登录用户
     * @return 分页结果
     */
    @Override
    public Page<ChatMessage> ChatHistoryByPage(Long conversationId, int pageSize,
                                               LocalDateTime lastCreateTime, User loginUser){
        ThrowUtils.throwIf(conversationId == null || conversationId < 0, ErrorCode.PARAMS_ERROR, "会话ID不为空");
        ThrowUtils.throwIf(pageSize < 0 || pageSize > 50, ErrorCode.PARAMS_ERROR, "页面大小必须在1-50之间");
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR);
        // 权限验证，只有当前用户 or 管理员才能查看对话历史
        ChatConversation chatConversation = chatConversationService.getById(conversationId);
        ThrowUtils.throwIf(chatConversation == null, ErrorCode.NOT_FOUND_ERROR, "会话不存在");
        boolean isAdmin = UserConstant.ADMIN_ROLE.equals(loginUser.getRole());
        boolean isCreator = loginUser.getId().equals(chatConversation.getUserId());
        ThrowUtils.throwIf(!isCreator && !isAdmin, ErrorCode.NO_AUTH_ERROR, "无权查看该会话");
        // 构造查询条件
        ChatHistoryQueryRequest queryRequest = new ChatHistoryQueryRequest();
        queryRequest.setConversationId(conversationId);
        queryRequest.setCreateTime(lastCreateTime);
        QueryWrapper queryWrapper = this.getQueryWrapper(queryRequest);
        //查询数据
        return this.page(Page.of(1, pageSize), queryWrapper);
    }

}




