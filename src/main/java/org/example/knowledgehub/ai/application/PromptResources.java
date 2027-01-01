package org.example.knowledgehub.ai.application;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

public final class PromptResources {

    /** 限制：仅通过静态方法读取提示词资源。 */
    private PromptResources() {}

    /** 加载：按 UTF-8 读取应用随包发布的提示词。 */
    public static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException error) {
            // 启动时暴露缺少提示词的部署问题。
            throw new UncheckedIOException("无法读取提示词 " + path, error);
        }
    }
}
