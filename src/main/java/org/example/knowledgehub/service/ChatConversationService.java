package org.example.knowledgehub.service;

import org.example.knowledgehub.model.entity.ChatConversation;
import com.baomidou.mybatisplus.extension.service.IService;
import org.example.knowledgehub.model.entity.User;
import reactor.core.publisher.Flux;

import java.util.List;

/**
* @author 12494
* @description 针对表【chat_conversation(AI会话记录表)】的数据库操作Service
* @createDate 2026-04-27 19:42:09
*/
public interface ChatConversationService extends IService<ChatConversation> {

    /**
     * 创建会话
     * @param userMessage 用户提示词
     * @param loginUser 请求
     * @return 返回会话id
     */
    Long createConversation(String userMessage, User loginUser);

    /**
     * 与AI进行对话
     * @param conversationId 会话ID
     * @param userMessage 用户提示词
     * @param loginUser 当前登录用户
     * @return 流式输出
     */
    Flux<String> chatWithAi(Long conversationId, String userMessage, User loginUser);

    /**
     * 删除会话
     * @param conversationId 会话ID
     * @return 是否删除成功
     */
    boolean deleteConversationById(Long conversationId);

    /**
     * 重命名会话
     * @param conversationId 会话ID
     * @param title 新标题
     * @param loginUser 当前登录用户
     * @return 是否重命名成功
     */
    boolean renameConversation(Long conversationId, String title, User loginUser);

    /**
     * 查询当前用户的会话列表
     * @param loginUser 当前登录用户
     * @return 会话列表
     */
    List<ChatConversation> listConversationByUser(User loginUser);

}
