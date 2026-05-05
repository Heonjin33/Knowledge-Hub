package org.example.knowledgehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.knowledgehub.model.dto.ai.ChatHistoryQueryRequest;
import org.example.knowledgehub.model.entity.ChatMessage;
import com.baomidou.mybatisplus.extension.service.IService;
import org.example.knowledgehub.model.entity.User;

import java.time.LocalDateTime;


public interface ChatMessageService extends IService<ChatMessage> {

        /**
         * 将聊天内容存入到数据库中
         * @param conversationId 会话ID
         * @param userId 用户ID
         * @param message 消息内容
         * @param messageType 消息类型
         * @return 是否成功保存
         */
        Boolean addChatMessage(Long conversationId, Long userId, String message, String messageType);

        /**
         * 将聊天内容和引用文档一起存入数据库中。
         * <p>
         * 该方法主要用于 AI 回复：当本轮回答使用了知识片段时，把引用信息写入
         * chat_message.reference_docs 字段。原有 addChatMessage 方法保持不变，
         * 避免影响用户消息和其他已有调用点。
         *
         * @param conversationId 会话ID
         * @param userId 用户ID
         * @param message 消息内容
         * @param messageType 消息类型
         * @param referenceDocs RAG 引用文档 JSON 数组字符串；没有引用时可为 null
         * @return 是否成功保存
         */
        Boolean addChatMessage(Long conversationId, Long userId, String message, String messageType, String referenceDocs);

        /**
         * 构造 QueryWrapper
         * @param chatHistoryQueryRequest 请求
         * @return 返回包装好的 QueryWrapper对象
         */
        QueryWrapper getQueryWrapper(ChatHistoryQueryRequest chatHistoryQueryRequest);

        /**
         * 分页查询对话历史，渲染到前端
         * @param conversationId 会话ID
         * @param pageSize 分页大小
         * @param lastCreateTime 最后一个时间--游标
         * @param loginUser 当前登录用户
         * @return 分页结果
         */
        Page<ChatMessage> ChatHistoryByPage(Long conversationId, int pageSize, LocalDateTime lastCreateTime, User loginUser);
}
