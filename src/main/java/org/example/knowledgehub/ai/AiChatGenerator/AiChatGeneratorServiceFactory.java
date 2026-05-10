package org.example.knowledgehub.ai.AiChatGenerator;

import dev.langchain4j.community.store.memory.chat.redis.RedisChatMemoryStore;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.input.PromptTemplate;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.injector.DefaultContentInjector;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.ai.RagReferenceContext;
import org.example.knowledgehub.model.dto.rag.RagSearchTestRequest;
import org.example.knowledgehub.model.vo.rag.RagSearchMatchVO;
import org.example.knowledgehub.service.RagDocumentService;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
public class AiChatGeneratorServiceFactory {

    /**
     * 检索不到相关知识时注入给大模型的兜底内容。
     * 这段内容只会进入模型输入，不会返回给前端
     */
    private static final String NO_RELEVANT_KNOWLEDGE_CONTEXT = """
            没有可用的补充信息。
            如果学生提出的是常规考研英语问题，例如词汇、短语、语法、长难句、翻译、写作句型或题型技巧，请基于你的专业能力直接回答。
            只有当学生的问题必须依赖具体原文、题干、选项、段落或作文内容，而对话中没有提供这些内容时，才自然提醒学生补充材料。
            不要提及"当前资料""知识库""检索""上下文""RAG"等系统实现信息。
            """;

    /**
     * 知识上下文注入模板。
     * userMessage 是学生原始问题，contents 是向量库召回的片段；这些内容只作为隐藏上下文辅助回答。
     */
    private static final PromptTemplate KNOWLEDGE_CONTEXT_PROMPT_TEMPLATE = PromptTemplate.from("""
            {{userMessage}}

            【补充信息】
            下面内容只供你内部辅助判断。不要向学生提及这些内容来自知识库、检索、RAG、参考资料或上下文注入。

            使用规则：
            1. 只使用与学生问题直接相关、能够支持回答的内容。
            2. 无关内容必须忽略，不要强行整合进答案。
            3. 如果下面内容与问题只是关键词相似，但不能直接支持回答，请忽略这些内容。
            4. 对于常规考研英语问题，即使下面内容不可用，也应基于你的专业能力正常回答。
            5. 只有当问题必须依赖具体原文、题干、选项、段落或作文内容，而学生没有提供时，才自然提醒学生补充材料。
            6. 不要说"根据当前资料无法确定""当前资料不足""知识库没有相关内容""检索不到相关内容"等表达。

            {{contents}}
            """);

    /**
     * 使用 ObjectFactory 延迟获取 prototype ChatModel。
     * 每次调用 getObject() 都会从 Spring 容器获取一个新的实例，从而实现多并发调用。
     */
    @Resource
    private ObjectFactory<ChatModel> chatModelFactory;

    /**
     * 使用 ObjectFactory 延迟获取 prototype StreamingChatModel。
     */
    @Resource
    private ObjectFactory<StreamingChatModel> streamingChatModelFactory;

    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;

    @Resource
    private RagDocumentService ragDocumentService;

    @Resource
    private RagReferenceContext ragReferenceContext;

    /**
     * 创建带知识检索增强的聊天服务实例。
     * 每次调用都会创建新的 AiChatGeneratorService，实现真正的多并发支持。
     */
    public AiChatGeneratorService createChatService() {
        return AiServices.builder(AiChatGeneratorService.class)
                .chatModel(chatModelFactory.getObject())
                .streamingChatModel(streamingChatModelFactory.getObject())
                .retrievalAugmentor(buildKnowledgeRetrievalAugmentor())
                .chatMemoryProvider(memoryId ->
                    MessageWindowChatMemory.builder()
                            .id(memoryId)
                            .maxMessages(20)
                            .chatMemoryStore(redisChatMemoryStore)
                            .build()
                ).build();
    }

    /**
     * 创建会话标题生成服务实例（无知识检索增强）。
     * 每次调用都会创建新的实例。
     */
    public AiChatGeneratorService createConversationTitleService() {
        return AiServices.builder(AiChatGeneratorService.class)
                .chatModel(chatModelFactory.getObject())
                .chatMemoryProvider(memoryId ->
                        MessageWindowChatMemory.builder()
                                .id(memoryId)
                                .maxMessages(20)
                                .chatMemoryStore(redisChatMemoryStore)
                                .build()
                ).build();
    }

    /**
     * 构建知识检索增强器。
     * 这里使用自定义注入模板，让召回片段作为隐藏上下文进入模型，不改变前端响应和数据库消息结构。
     *
     * @return 已配置好的检索增强器
     */
    private RetrievalAugmentor buildKnowledgeRetrievalAugmentor() {
        return DefaultRetrievalAugmentor.builder()
                .contentRetriever(buildSafeContentRetriever())
                .contentInjector(new DefaultContentInjector(KNOWLEDGE_CONTEXT_PROMPT_TEMPLATE))
                .build();
    }

    /**
     * 构建安全的知识检索器。
     * <p>
     * 这里不直接使用 LangChain4j 的 EmbeddingStoreContentRetriever。
     * 当前 Qdrant 召回结果可能不返回原始向量，LangChain4j 在本地重新计算分数时会出现
     * "0 维向量 vs 1024 维向量"的维度不一致异常。
     * 因此复用 RagDocumentServiceImpl.searchTest 中已经验证过的 Qdrant HTTP 搜索流程：
     * 只取 Qdrant 返回的 score 和 payload，不要求返回 vector。
     * <p>
     * 正常情况下返回向量库召回内容；没有相关内容时返回一段隐藏兜底提示，避免模型凭空补充。
     * 如果向量库或 embedding 服务临时异常，则返回空结果，让原有 AI 对话能力继续可用，避免影响已有功能。
     *
     * @return 带异常兜底的内容检索器
     */
    private ContentRetriever buildSafeContentRetriever() {
        return query -> {
            try {
                RagSearchTestRequest request = new RagSearchTestRequest();
                request.setQuery(query.text());

                List<RagSearchMatchVO> matches = ragDocumentService.searchTest(request);
                ragReferenceContext.record(query.text(), matches);

                List<Content> contents = matches.stream()
                        .map(RagSearchMatchVO::getText)
                        .filter(text -> text != null && !text.isBlank())
                        .map(Content::from)
                        .toList();

                if (contents == null || contents.isEmpty()) {
                    return List.of(Content.from(NO_RELEVANT_KNOWLEDGE_CONTEXT));
                }
                return contents;
            } catch (Exception e) {
                log.warn("知识检索失败，本轮对话将跳过知识增强。query={}", query.text(), e);
                return List.of();
            }
        };
    }
}
