package org.example.knowledgehub.ai.harness.context;

import org.example.knowledgehub.ai.harness.api.AiContextOverflowException;
import org.example.knowledgehub.ai.harness.api.AiMessage;
import org.example.knowledgehub.ai.harness.api.AiRequest;
import org.example.knowledgehub.ai.harness.capability.rag.RagCapability;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.ASSISTANT;
import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.SYSTEM;
import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.USER;

@Component
public class AiContextManager {

    private static final int REQUEST_OVERHEAD = 256;
    private static final int HISTORY_MESSAGE_OVERHEAD = 16;

    private final RagCapability rag;
    private final int defaultWindow;
    private final int chatOutput;
    private final int streamingOutput;

    public record Prepared(List<AiMessage> messages, List<RagSource> sources) {}

    /** 配置：复用模型输出上限并载入 Harness 默认上下文窗口。 */
    public AiContextManager(RagCapability rag,
                            @Value("${ai.harness.context-window-tokens:1000000}") int defaultWindow,
                            @Value("${langchain4j.open-ai.chat-model.max-tokens:8192}") int chatOutput,
                            @Value("${langchain4j.open-ai.streaming-chat-model.max-tokens:8192}") int streamingOutput) {
        this.rag = rag;
        this.defaultWindow = defaultWindow;
        this.chatOutput = chatOutput;
        this.streamingOutput = streamingOutput;
    }

    /** 校验：在读取记忆和发起流式响应前确认必需输入可以容纳。 */
    public void validateRequiredInput(AiRequest request, boolean streaming) {
        if (remaining(request, request.input(), streaming) < 0) {
            throw new AiContextOverflowException();
        }
    }

    /** 装配：依次确定本轮输入、选取最近历史并按模型角色顺序构造上下文。 */
    public Prepared prepare(AiRequest request, boolean streaming) {
        String input = request.input();
        List<RagSource> sources = List.of();
        // 优先保留必需输入，仅在增强后的文本放得下时附上召回来源。
        if (request.rag() != null) {
            var augmentation = rag.augment(input, request.rag());
            if (remaining(request, augmentation.modelInput(), streaming) >= 0) {
                input = augmentation.modelInput();
                sources = augmentation.sources();
            }
        }
        List<AiMessage> messages = new ArrayList<>();
        if (request.systemPrompt() != null) {
            messages.add(new AiMessage(SYSTEM, request.systemPrompt()));
        }
        AiMessage current = new AiMessage(USER, input);
        if (request.memory() != null) {
            // 读取本轮之前的历史，裁剪结果仅影响模型输入，随后按存储策略记录当前问题。
            messages.addAll(fitHistory(request.memory().history(), remaining(request, input, streaming)));
            request.memory().recordInput(request.systemPrompt(), input);
        }
        messages.add(current);
        return new Prepared(List.copyOf(messages), sources);
    }

    /** 筛选：保留预算允许的最近历史，避免裁剪时拆开已有的问答对。 */
    private List<AiMessage> fitHistory(List<AiMessage> history, long budget) {
        // 系统提示使用当前请求的版本，旧窗口开头缺少问题的回答也不单独注入。
        var turns = history.stream().filter(message -> message.role() != SYSTEM).toList();
        var selected = new LinkedList<AiMessage>();
        for (int index = turns.size() - 1; index >= 0; index--) {
            AiMessage last = turns.get(index);
            if (last.role() == ASSISTANT) {
                if (index == 0 || turns.get(index - 1).role() != USER) {
                    continue;
                }
                AiMessage question = turns.get(--index);
                budget -= historyCost(last) + historyCost(question);
                if (budget < 0) {
                    break;
                }
                selected.addFirst(last);
                selected.addFirst(question);
            } else {
                // 老助教记忆可能包含生成失败前已保存的独立问题。
                budget -= historyCost(last);
                if (budget < 0) {
                    break;
                }
                selected.addFirst(last);
            }
        }
        return selected;
    }

    /** 估算：为输出、协议开销、系统提示和本轮输入预留容量。 */
    private long remaining(AiRequest request, String input, boolean streaming) {
        int window = request.contextWindowTokens() == null ? defaultWindow : request.contextWindowTokens();
        return (long) window - (streaming ? streamingOutput : chatOutput) - REQUEST_OVERHEAD
                - inputSize(request.systemPrompt()) - inputSize(input);
    }

    /** 估算：计算单条历史消息的文本和角色开销。 */
    private long historyCost(AiMessage message) {
        return (long) HISTORY_MESSAGE_OVERHEAD + inputSize(message.text());
    }

    /** 估算：沿用 UTF-8 字节数保守计算文本输入大小。 */
    private int inputSize(String text) {
        return text == null ? 0 : text.getBytes(StandardCharsets.UTF_8).length;
    }
}
