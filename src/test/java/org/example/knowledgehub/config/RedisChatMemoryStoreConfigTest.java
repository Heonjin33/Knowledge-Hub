package org.example.knowledgehub.config;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import redis.clients.jedis.UnifiedJedis;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisChatMemoryStoreConfigTest {

    @Test
    void continuesLegacyStringSessionUsingTheSameKeyAndTtl() {
        var config = new RedisChatMemoryStoreConfig();
        config.setHost("127.0.0.1");
        config.setPort(6379);
        config.setPassword("");
        config.setTtl(120);

        try (var clients = mockConstruction(UnifiedJedis.class)) {
            var store = config.redisChatMemoryStore();
            var client = clients.constructed().getFirst();
            String sessionKey = "chat-memory:42";
            when(client.get(sessionKey)).thenReturn("""
                    [{"type":"USER","contents":[{"type":"TEXT","text":"previous question"}]}]
                    """);
            when(client.setex(eq(sessionKey), eq(120L), anyString())).thenReturn("OK");

            var previousMessage = UserMessage.from("previous question");
            assertEquals(List.of(previousMessage), store.getMessages(42L));

            List<ChatMessage> continuedHistory = List.of(previousMessage, AiMessage.from("new answer"));
            store.updateMessages(42L, continuedHistory);

            var storedJson = ArgumentCaptor.forClass(String.class);
            verify(client).setex(eq(sessionKey), eq(120L), storedJson.capture());
            assertEquals(continuedHistory, ChatMessageDeserializer.messagesFromJson(storedJson.getValue()));
        }
    }
}
