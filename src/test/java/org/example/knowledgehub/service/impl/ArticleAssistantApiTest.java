package org.example.knowledgehub.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.PartialResponse;
import dev.langchain4j.model.chat.response.PartialResponseContext;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.chat.response.StreamingHandle;
import org.example.knowledgehub.ai.application.PromptResources;
import org.example.knowledgehub.ai.application.article.ArticleAssistantMemory;
import org.example.knowledgehub.ai.application.article.ArticleAssistantService;
import org.example.knowledgehub.ai.harness.AiHarness;
import org.example.knowledgehub.ai.harness.adapter.langchain4j.LangChain4jExecutor;
import org.example.knowledgehub.ai.harness.capability.rag.RagCapability;
import org.example.knowledgehub.ai.harness.context.AiContextManager;
import org.example.knowledgehub.controller.ArticleAssistantController;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.mapper.community.CommunityPostMapper;
import org.example.knowledgehub.model.entity.CommunityPost;
import org.example.knowledgehub.model.entity.CommunityPostFormat;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

class ArticleAssistantApiTest {

    private static final String PATH = "/community/posts/42/assistant/stream";
    private static final String MARKDOWN = "## 用法\n\n行内代码 `designated`\n\n```text\n    缩进\n```\n";
    private static final String FIRST_ID = "d1067287-9800-4625-8efa-6eb8f5bb42a1";

    private final UserService users = mock(UserService.class);
    private final CommunityPostMapper posts = mock(CommunityPostMapper.class);
    private final StreamingChatModel model = mock(StreamingChatModel.class);
    private final ObjectMapper json = new ObjectMapper();
    private ArticleAssistantService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        createMvc(1_000_000);
        when(users.getLoginUser(any())).thenReturn(User.builder().id(1L).build());
    }

    /** 验证：首轮模型输入使用服务端保存的文章和本轮问题。 */
    @Test
    void streamsOnlyTheStoredArticleAndCurrentTurnToTheModel() throws Exception {
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        respond(false);

        String response = readStream("""
                {"question":" 为什么用这个词？ ","selectedText":" designated ",
                 "title":"伪造标题","content":"伪造正文","comments":["评论不能注入"],"history":["旧问题"]}
                """);
        assertThat(response).contains("event:session", "\"d\":\"这里表示 \"", "event:done", "data:[DONE]");

        var capture = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model).chat(capture.capture(), any(StreamingChatResponseHandler.class));
        var messages = capture.getValue().messages();
        assertThat(messages).hasSize(2);
        assertThat(messages.getFirst()).isInstanceOf(SystemMessage.class);
        JsonNode turn = new ObjectMapper().readTree(((UserMessage) messages.getLast()).singleText());
        assertThat(turn.size()).isEqualTo(3);
        assertThat(turn.path("article").size()).isEqualTo(2);
        assertThat(turn.path("article").path("title").asText()).isEqualTo("文章标题");
        assertThat(turn.path("article").path("content").asText()).isEqualTo(MARKDOWN);
        assertThat(turn.path("question").asText()).isEqualTo("为什么用这个词？");
        assertThat(turn.path("selectedText").asText()).isEqualTo("designated");
    }

    @Test
    void providerFailureEndsWithAnErrorEventAndNoDoneEvent() throws Exception {
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        respond(true);

        assertThat(readStream("{\"question\":\"讲了什么？\"}"))
                .contains("event:error", "\"code\":50000")
                .doesNotContain("event:done", "provider details");
    }

    @Test
    void rejectsInvalidRequestsAndUnavailableArticlesBeforeOpeningAStream() throws Exception {
        send("{").andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(40000));
        send("{\"question\":42}").andExpect(jsonPath("$.code").value(40000));
        send("{\"question\":\"问题\",\"selectedText\":\"" + "词".repeat(2_001) + "\"}")
                .andExpect(jsonPath("$.code").value(40000));
        send("{\"question\":\"问题\"}").andExpect(jsonPath("$.code").value(40400));

        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.PLAIN));
        send("{\"question\":\"问题\"}").andExpect(jsonPath("$.code").value(40000));
        when(users.getLoginUser(any())).thenThrow(new BusinessException(ErrorCode.NOT_LOGIN_ERROR));
        send("{\"question\":\"问题\"}").andExpect(jsonPath("$.code").value(40100));
        verifyNoInteractions(model);
    }

    @Test
    void rejectsAnArticleThatCannotFitTheModelBudgetWithoutTruncating() throws Exception {
        createMvc(8_300);
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));

        send("{\"question\":\"讲了什么？\"}").andExpect(jsonPath("$.code").value(50001));
        verifyNoInteractions(model);
    }

    /** 验证：同一窗口的追问携带完整历史和首轮文章快照。 */
    @Test
    void followUpRecallsThePriorTurnAndKeepsTheOriginalArticle() throws Exception {
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        when(posts.selectAssistantFormat(42L)).thenReturn(CommunityPostFormat.MARKDOWN);
        respond(false);

        // 首轮返回会话 ID，续问只发送新问题并沿用该 ID。
        String first = "{\"turnId\":\"" + FIRST_ID + "\",\"question\":\"为什么用 designated？\",\"selectedText\":\"designated\"}";
        assertThat(readStream(first)).contains("event:session", FIRST_ID);
        readStream(question("再举个例子", UUID.randomUUID().toString(), FIRST_ID));

        // 历史只含首轮问题、选区和完整回答，原始 Markdown 仍出现在当前模型输入中。
        var capture = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model, times(2)).chat(capture.capture(), any(StreamingChatResponseHandler.class));
        var messages = capture.getValue().messages();
        assertThat(messages).hasSize(4);
        assertThat(messages.getFirst()).isInstanceOf(SystemMessage.class);
        JsonNode prior = json.readTree(((UserMessage) messages.get(1)).singleText());
        assertThat(prior.path("question").asText()).isEqualTo("为什么用 designated？");
        assertThat(prior.path("selectedText").asText()).isEqualTo("designated");
        assertThat(prior.has("article")).isFalse();
        assertThat(((AiMessage) messages.get(2)).text()).isEqualTo("这里表示 专门划定");
        JsonNode current = json.readTree(((UserMessage) messages.getLast()).singleText());
        assertThat(current.path("question").asText()).isEqualTo("再举个例子");
        assertThat(current.path("article").path("content").asText()).isEqualTo(MARKDOWN);
        verify(posts).selectAssistantSource(42L);
    }

    /** 验证：重复收到完成请求时回放答案，并拦截其他读者或文章访问同一会话。 */
    @Test
    void replaysCompletedTurnsAndIsolatesAccountsArticlesAndWindows() throws Exception {
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        when(posts.selectAssistantFormat(42L)).thenReturn(CommunityPostFormat.MARKDOWN);
        when(posts.selectAssistantFormat(43L)).thenReturn(CommunityPostFormat.MARKDOWN);
        respond(false);

        // 即使首轮 session 事件没有到达，使用相同轮次 ID 也能回放。
        String first = question("问题", FIRST_ID, null);
        readStream(first);
        assertThat(readStream(first)).contains("专门划定", "event:done");
        verify(model).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));

        // 新窗口没有会话 ID，使用相同文章时仍然只带自己的本轮消息。
        readStream(question("新窗口", UUID.randomUUID().toString(), null));
        var capture = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model, times(2)).chat(capture.capture(), any(StreamingChatResponseHandler.class));
        assertThat(capture.getValue().messages()).hasSize(2);

        String followUp = question("其他窗口", UUID.randomUUID().toString(), FIRST_ID);
        mvc.perform(post("/community/posts/43/assistant/stream").contentType(MediaType.APPLICATION_JSON)
                .content(followUp)).andExpect(jsonPath("$.code").value(40430));
        when(users.getLoginUser(any())).thenReturn(User.builder().id(2L).build());
        send(followUp).andExpect(jsonPath("$.code").value(40430));
    }

    /** 验证：生成失败或被取消的轮次都不会进入下一轮历史。 */
    @Test
    void excludesFailedAndCancelledTurnsFromMemory() throws Exception {
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        when(posts.selectAssistantFormat(42L)).thenReturn(CommunityPostFormat.MARKDOWN);
        respond(true);
        assertThat(readStream(question("失败的问题", FIRST_ID, null))).contains("event:error");

        // 模拟带取消句柄的未完成回复，确认订阅取消能通知模型。
        var handle = mock(StreamingHandle.class);
        doAnswer(invocation -> {
            StreamingChatResponseHandler handler = invocation.getArgument(1);
            handler.onPartialResponse(new PartialResponse("半截回答"), new PartialResponseContext(handle));
            return null;
        }).when(model).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));
        var cancelled = service.answer(1L, 42L, FIRST_ID, UUID.randomUUID().toString(), "取消的问题", null);
        var received = new CountDownLatch(1);
        var subscription = cancelled.chunks().subscribe(chunk -> received.countDown());
        try {
            assertThat(received.await(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            subscription.dispose();
        }
        verify(handle).cancel();

        // 同一会话继续提问时，模型只收到系统提示和当前问题。
        respond(false);
        readStream(question("新问题", UUID.randomUUID().toString(), FIRST_ID));
        var capture = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model, times(3)).chat(capture.capture(), any(StreamingChatResponseHandler.class));
        assertThat(capture.getValue().messages()).hasSize(2);
    }

    /** 验证：历史窗口淘汰旧问答时保留完整文章。 */
    @Test
    void keepsOnlyRecentCompletedTurnsWithoutEvictingTheArticle() throws Exception {
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        when(posts.selectAssistantFormat(42L)).thenReturn(CommunityPostFormat.MARKDOWN);
        respond(false);
        readStream(question("第1轮", FIRST_ID, null));

        // 第八轮只能使用第 2 到第 7 轮的完整问答。
        for (int index = 2; index <= 8; index++) {
            readStream(question("第" + index + "轮", UUID.randomUUID().toString(), FIRST_ID));
        }
        var capture = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model, times(8)).chat(capture.capture(), any(StreamingChatResponseHandler.class));
        var messages = capture.getValue().messages();
        assertThat(messages).hasSize(14);
        assertThat(((UserMessage) messages.get(1)).singleText()).contains("第2轮");
        assertThat(json.readTree(((UserMessage) messages.getLast()).singleText()).path("article").path("content").asText())
                .isEqualTo(MARKDOWN);
    }

    /** 验证：Harness 裁剪文章历史时保留完整正文，并保留被裁剪轮次的回放能力。 */
    @Test
    void fitsRecentArticleTurnsWithinTheSharedBudgetWithoutChangingReplay() throws Exception {
        int promptBytes = PromptResources.read("prompt/article/system.txt").getBytes(StandardCharsets.UTF_8).length;
        createMvc(8_192 + 256 + promptBytes + 1_050);
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        when(posts.selectAssistantFormat(42L)).thenReturn(CommunityPostFormat.MARKDOWN);
        respond(false);
        String first = question("旧".repeat(220), FIRST_ID, null);
        String recent = "近".repeat(130);

        readStream(first);
        readStream(question(recent, UUID.randomUUID().toString(), FIRST_ID));
        readStream(question("继续解释", UUID.randomUUID().toString(), FIRST_ID));

        // 第三轮预算只能放下最近的完整问答，第一轮仍可以从会话存储中回放。
        var capture = ArgumentCaptor.forClass(ChatRequest.class);
        verify(model, times(3)).chat(capture.capture(), any(StreamingChatResponseHandler.class));
        var messages = capture.getValue().messages();
        assertThat(messages).hasSize(4);
        assertThat(json.readTree(((UserMessage) messages.get(1)).singleText()).path("question").asText()).isEqualTo(recent);
        assertThat(messages.get(2)).isEqualTo(AiMessage.from("这里表示 专门划定"));
        assertThat(json.readTree(((UserMessage) messages.getLast()).singleText()).path("article").path("content").asText())
                .isEqualTo(MARKDOWN);
        assertThat(readStream(first)).contains("event:done");
        verify(model, times(3)).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));
    }

    /** 装配：用进程内 Redis 模拟器和流式模型替身组装文章问答接口。 */
    private void createMvc(int contextWindowTokens) {
        var context = new AiContextManager(new RagCapability(), 1_000_000, 8_192, 8_192);
        var harness = new AiHarness(new LangChain4jExecutor(() -> null, () -> model), context);
        service = new ArticleAssistantService(posts, harness, new ArticleAssistantMemory(mockRedis(), json), contextWindowTokens);
        mvc = MockMvcBuilders.standaloneSetup(new ArticleAssistantController(users, service)).build();
    }

    /** 模拟：在接口测试中实现 Redis 的读取、初次写入和原子比较更新。 */
    @SuppressWarnings("unchecked")
    private StringRedisTemplate mockRedis() {
        var redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        var store = new ConcurrentHashMap<String, String>();
        when(redis.opsForValue()).thenReturn(values);
        when(values.getAndExpire(anyString(), any(Duration.class))).thenAnswer(call -> store.get(call.getArgument(0)));
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenAnswer(call -> store.putIfAbsent(call.getArgument(0), call.getArgument(1)) == null);

        // 用相同的比较并替换语义模拟 Redis 脚本，保留对原始值的检查。
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString()))
                .thenAnswer(call -> store.replace(call.<List<String>>getArgument(1).getFirst(), call.getArgument(2),
                        call.getArgument(3)) ? 1L : 0L);
        return redis;
    }

    /** 构造：生成只有当前问题、轮次 ID 和可选会话 ID 的请求。 */
    private String question(String question, String turnId, String conversationId) {
        var body = json.createObjectNode().put("question", question).put("turnId", turnId);
        if (conversationId != null) body.put("articleConversationId", conversationId);
        return body.toString();
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_EVENT_STREAM)
                .content(body));
    }

    private String readStream(String body) throws Exception {
        MvcResult result = send(body).andExpect(request().asyncStarted()).andReturn();
        return mvc.perform(asyncDispatch(result)).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void respond(boolean fail) {
        doAnswer(invocation -> {
            StreamingChatResponseHandler handler = invocation.getArgument(1);
            handler.onPartialResponse("这里表示 ");
            if (fail) handler.onError(new IllegalStateException("provider details"));
            else {
                handler.onPartialResponse("专门划定");
                handler.onCompleteResponse(ChatResponse.builder().aiMessage(AiMessage.from("这里表示 专门划定")).build());
            }
            return null;
        }).when(model).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));
    }

    private CommunityPost article(CommunityPostFormat format) {
        var article = new CommunityPost();
        article.setContentFormat(format);
        article.setTitle("文章标题");
        article.setContent(MARKDOWN);
        return article;
    }
}
