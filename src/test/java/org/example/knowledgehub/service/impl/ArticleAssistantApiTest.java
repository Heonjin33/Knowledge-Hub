package org.example.knowledgehub.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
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

    private final UserService users = mock(UserService.class);
    private final CommunityPostMapper posts = mock(CommunityPostMapper.class);
    private final StreamingChatModel model = mock(StreamingChatModel.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        createMvc(1_000_000);
        when(users.getLoginUser(any())).thenReturn(User.builder().id(1L).build());
    }

    @Test
    void streamsOnlyTheStoredArticleAndCurrentTurnToTheModel() throws Exception {
        when(posts.selectAssistantSource(42L)).thenReturn(article(CommunityPostFormat.MARKDOWN));
        respond(false);

        String response = readStream("""
                {"question":" 为什么用这个词？ ","selectedText":" designated ",
                 "title":"伪造标题","content":"伪造正文","comments":["评论不能注入"],"history":["旧问题"]}
                """);
        assertThat(response).contains("\"d\":\"这里表示 \"", "event:done", "data:[DONE]");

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

    private void createMvc(int contextWindowTokens) {
        var service = new ArticleAssistantService(posts, () -> model, contextWindowTokens, 8_192);
        mvc = MockMvcBuilders.standaloneSetup(new ArticleAssistantController(users, service)).build();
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
