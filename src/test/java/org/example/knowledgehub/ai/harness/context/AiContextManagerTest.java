package org.example.knowledgehub.ai.harness.context;

import org.example.knowledgehub.ai.harness.api.AiContextOverflowException;
import org.example.knowledgehub.ai.harness.api.AiConversationMemory;
import org.example.knowledgehub.ai.harness.api.AiMessage;
import org.example.knowledgehub.ai.harness.api.AiRequest;
import org.example.knowledgehub.ai.harness.capability.rag.RagCapability;
import org.example.knowledgehub.ai.harness.capability.rag.RagOptions;
import org.example.knowledgehub.ai.harness.capability.rag.RagSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.ASSISTANT;
import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.SYSTEM;
import static org.example.knowledgehub.ai.harness.api.AiMessage.Role.USER;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AiContextManagerTest {

    private final AiConversationMemory memory = mock(AiConversationMemory.class);

    /** 验证：共享裁剪保留最近完整问答和本轮必需输入。 */
    @Test
    void keepsOnlyCompleteRecentPairsWithinTheBudget() {
        var context = new AiContextManager(new RagCapability(), 320, 20, 20);
        var question = new AiMessage(USER, "q");
        var answer = new AiMessage(ASSISTANT, "a");
        when(memory.history()).thenReturn(List.of(new AiMessage(SYSTEM, "old system"),
                new AiMessage(USER, "old question"), new AiMessage(ASSISTANT, "old answer"), question, answer));
        var request = new AiRequest("prompt", "now", null, memory, null);

        context.validateRequiredInput(request, true);
        assertThat(context.prepare(request, true).messages())
                .containsExactly(new AiMessage(SYSTEM, "prompt"), question, answer, new AiMessage(USER, "now"));
        verify(memory).recordInput("prompt", "now");
    }

    /** 验证：流式与同步的输出上限分别生效，超限时不访问记忆。 */
    @Test
    void checksRequiredInputBeforeReadingMemory() {
        var context = new AiContextManager(new RagCapability(), 300, 5, 20);
        var request = new AiRequest("prompt", "now".repeat(9), null, memory, 305);

        context.validateRequiredInput(request, false);
        assertThatThrownBy(() -> context.validateRequiredInput(request, true)).isInstanceOf(AiContextOverflowException.class);
        verifyNoInteractions(memory);
    }

    /** 验证：可选知识超出预算时只发送原问题，结果也不附带未使用的引用。 */
    @Test
    void omitsRagAndItsReferencesWhenTheAugmentedInputCannotFit() {
        var context = new AiContextManager(new RagCapability(), 300, 10, 10);
        var source = new RagSource("point", 1, 9L, "doc", "context".repeat(100), 0.9);
        var options = new RagOptions((question, limit, score) -> List.of(source), 5, 0.65,
                (question, knowledge) -> question + knowledge, "no results");
        var request = new AiRequest("prompt", "original", options, memory, null);

        context.validateRequiredInput(request, true);
        var prepared = context.prepare(request, true);
        assertThat(prepared.messages()).containsExactly(new AiMessage(SYSTEM, "prompt"), new AiMessage(USER, "original"));
        assertThat(prepared.sources()).isEmpty();
        verify(memory).recordInput("prompt", "original");
    }
}
