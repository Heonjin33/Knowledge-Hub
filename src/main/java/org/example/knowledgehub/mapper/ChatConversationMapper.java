package org.example.knowledgehub.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.example.knowledgehub.model.entity.ChatConversation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;


public interface ChatConversationMapper extends BaseMapper<ChatConversation> {

    /**
     * 每次用户或AI发送成功消息后，修改数据库中 message_count 字段
     * @param conversationId 会话ID
     */
    @Update("UPDATE chat_conversation SET message_count = message_count + 1 WHERE id = #{id}")
    void incrementMessageCount(@Param("id") Long conversationId);

}




