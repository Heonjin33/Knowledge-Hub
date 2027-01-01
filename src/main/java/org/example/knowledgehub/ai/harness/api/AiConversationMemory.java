package org.example.knowledgehub.ai.harness.api;

import java.util.List;

public interface AiConversationMemory {

    /** 读取：按时间顺序返回本轮开始前的会话消息。 */
    List<AiMessage> history();

    /** 记录：在发起模型调用前按存储策略保存本轮输入。 */
    default void recordInput(String systemPrompt, String modelInput) {}

    /** 提交：在模型成功完成后按存储策略保存本轮完整回答。 */
    void recordAnswer(String answer);
}
