package org.example.knowledgehub.ai.harness.api;

public class AiContextOverflowException extends RuntimeException {

    /** 报告：提示调用方本轮必需输入已超出模型容量。 */
    public AiContextOverflowException() {
        super("本轮必需内容超过模型输入容量");
    }
}
