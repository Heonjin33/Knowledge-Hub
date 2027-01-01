package org.example.knowledgehub.ai.application.article;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.example.knowledgehub.ai.harness.api.AiConversationMemory;
import org.example.knowledgehub.ai.harness.api.AiMessage;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Repository
@RequiredArgsConstructor
public class ArticleAssistantMemory {

    private static final Duration TTL = Duration.ofHours(1);
    private static final int HISTORY_LIMIT = 6;
    private static final DefaultRedisScript<Long> COMMIT = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
            redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public record Turn(String id, String userMessage, String answer) {}

    public record Snapshot(String title, String content, List<Turn> turns) {}

    public record Session(String key, String savedValue, Snapshot snapshot) {}

    /** 绑定：将文章快照中的问答和本轮提交操作接到 Harness 记忆接口。 */
    AiConversationMemory conversation(Session session, String turnId, String userMessage) {
        return new AiConversationMemory() {
            /** 读取：将完整历史问答映射为按时间排序的角色消息。 */
            @Override
            public List<AiMessage> history() {
                // 持久化的问答只包含问题和选区，本轮正文由应用单独提供。
                return session.snapshot().turns().stream().flatMap(turn -> Stream.of(
                        new AiMessage(AiMessage.Role.USER, turn.userMessage()),
                        new AiMessage(AiMessage.Role.ASSISTANT, turn.answer()))).toList();
            }

            /** 提交：在模型给出非空完整回答后原子保存本轮问答。 */
            @Override
            public void recordAnswer(String answer) {
                ThrowUtils.throwIf(answer.isBlank(), ErrorCode.SYSTEM_ERROR, "文章助手没有生成回答，请重试");
                commit(session, new Turn(turnId, userMessage, answer));
            }
        };
    }

    /** 定位：按登录用户、文章和会话区分文章助手的 Redis 键。 */
    public String key(long userId, long postId, String conversationId) {
        return "article-assistant:" + userId + ":" + postId + ":" + conversationId;
    }

    /** 读取：加载会话快照并延长活跃会话的过期时间。 */
    public Session find(String key) {
        // 在读取时续期，避免会话在本轮生成过程中因原有 TTL 耗尽而过期。
        String value = redis.opsForValue().getAndExpire(key, TTL);
        return value == null ? null : new Session(key, value, decode(value));
    }

    /** 建立：为首轮保留文章快照，并在重复请求中沿用已经创建的会话。 */
    public Session create(String key, String title, String content) {
        Snapshot snapshot = new Snapshot(title, content, List.of());
        String value = encode(snapshot);
        // 首轮重试可以命中同一个键，只允许首个写入者决定文章版本。
        if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, value, TTL))) {
            return new Session(key, value, snapshot);
        }
        Session existing = find(key);
        ThrowUtils.throwIf(existing == null, ErrorCode.CHAT_CONVERSATION_NOT_FOUND, "文章会话已过期，请重新提问");
        return existing;
    }

    /** 提交：在会话未被其他请求更新时追加完整问答并保留最近六轮。 */
    public void commit(Session session, Turn turn) {
        Snapshot snapshot = session.snapshot();
        List<Turn> turns = new ArrayList<>(snapshot.turns());
        turns.add(turn);
        List<Turn> recent = turns.subList(Math.max(0, turns.size() - HISTORY_LIMIT), turns.size());
        String next = encode(new Snapshot(snapshot.title(), snapshot.content(), recent));

        // 仅提交基于当前历史生成的完整问答，过期或并发更新后的会话不能被旧响应覆盖。
        Long updated = redis.execute(COMMIT, List.of(session.key()), session.savedValue(), next,
                Long.toString(TTL.toMillis()));
        ThrowUtils.throwIf(!Long.valueOf(1).equals(updated), ErrorCode.OPERATION_ERROR,
                "会话已更新或过期，请重试本轮");
    }

    /** 编码：将文章和已完成的问答序列化为单个 Redis 值。 */
    private String encode(Snapshot snapshot) {
        try {
            return json.writeValueAsString(snapshot);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("文章会话编码失败", error);
        }
    }

    /** 解码：将 Redis 中的会话值恢复为文章快照和历史问答。 */
    private Snapshot decode(String value) {
        try {
            return json.readValue(value, Snapshot.class);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("文章会话解码失败", error);
        }
    }
}
