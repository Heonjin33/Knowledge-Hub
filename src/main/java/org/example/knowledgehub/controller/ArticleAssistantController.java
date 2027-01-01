package org.example.knowledgehub.controller;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.service.UserService;
import org.example.knowledgehub.ai.application.article.ArticleAssistantService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ArticleAssistantController {

    private static final String GENERATION_ERROR = "文章助手暂时无法完成回答，请重试";
    private static final MediaType SSE_UTF8 = new MediaType(MediaType.TEXT_EVENT_STREAM, StandardCharsets.UTF_8);

    private final UserService userService;
    private final ArticleAssistantService articleAssistantService;

    /** 应答：验证当前读者并推送会话 ID、本轮增量和完成事件。 */
    @PostMapping(value = "/community/posts/{postId}/assistant/stream", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Flux<ServerSentEvent<String>>> answer(@PathVariable("postId") String pathId, @RequestBody JsonNode body,
                                                                HttpServletRequest request) {
        // 会话归属使用 Session 中的账号和路径中的帖子，客户端不提供身份和文章材料。
        User reader = userService.getLoginUser(request);
        long postId = parsePostId(pathId);
        ThrowUtils.throwIf(!body.isObject(), ErrorCode.PARAMS_ERROR, "请求体必须是有效的 JSON 对象");
        var reply = articleAssistantService.answer(reader.getId(), postId,
                readText(body, "articleConversationId"), readText(body, "turnId"),
                readText(body, "question"), readText(body, "selectedText"));

        // 先发会话 ID，便于客户端在模型输出中断时重试同一会话。
        String session = JSONUtil.toJsonStr(Map.of("articleConversationId", reply.conversationId()));
        Flux<ServerSentEvent<String>> events = reply.chunks()
                .map(chunk -> ServerSentEvent.builder(JSONUtil.toJsonStr(Map.of("d", chunk))).build())
                .startWith(ServerSentEvent.builder(session).event("session").build())
                .concatWith(Mono.just(ServerSentEvent.builder("[DONE]").event("done").build()))
                .onErrorResume(error -> Mono.just(errorEvent(postId, error)));
        return ResponseEntity.ok().contentType(SSE_UTF8)
                .header("Cache-Control", "no-store").header("X-Accel-Buffering", "no").body(events);
    }

    /** 响应：在流开始前将无法解析的请求体转换为 JSON 参数错误。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BaseResponse<?>> invalidInput() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求体或文章 ID 无效"));
    }

    /** 响应：在流开始前返回登录、文章和会话校验的业务错误。 */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<BaseResponse<?>> businessError(BusinessException error) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(ResultUtils.error(error.getCode(), error.getMessage()));
    }

    /** 降级：将读取上下文时的意外异常转换为统一提示。 */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<BaseResponse<?>> unavailable(RuntimeException error) {
        log.warn("读取文章问答上下文失败 | type={}", error.getClass().getSimpleName());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(ResultUtils.error(ErrorCode.SYSTEM_ERROR, GENERATION_ERROR));
    }

    /** 封装：保留业务错误提示并隐藏流式模型的异常详情。 */
    private ServerSentEvent<String> errorEvent(long postId, Throwable error) {
        // 业务冲突可提示重试，其他异常只记录类型并返回统一的错误消息。
        Map<String, Object> details;
        if (error instanceof BusinessException business) {
            details = Map.of("code", business.getCode(), "message", business.getMessage());
        } else {
            log.warn("文章助手生成失败 | postId={} | type={}", postId, error.getClass().getSimpleName());
            details = Map.of("code", ErrorCode.SYSTEM_ERROR.getCode(), "message", GENERATION_ERROR);
        }
        return ServerSentEvent.builder(JSONUtil.toJsonStr(details)).event("error").build();
    }

    /** 校验：把路径中的十进制帖子 ID 转为 Java 正整数。 */
    private long parsePostId(String value) {
        String message = "postId 必须是有效的正整数";
        // 排除非十进制格式，并将溢出或非正数转为参数错误。
        ThrowUtils.throwIf(!value.matches("[0-9]+"), ErrorCode.PARAMS_ERROR, message);
        try {
            long postId = Long.parseLong(value);
            ThrowUtils.throwIf(postId <= 0, ErrorCode.PARAMS_ERROR, message);
            return postId;
        } catch (NumberFormatException error) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, message);
        }
    }

    /** 读取：提取 JSON 文本字段并将缺省值交由业务服务处理。 */
    private String readText(JsonNode body, String field) {
        JsonNode value = body.path(field);
        ThrowUtils.throwIf(!value.isMissingNode() && !value.isNull() && !value.isTextual(),
                ErrorCode.PARAMS_ERROR, field + " 必须是字符串");
        return value.textValue();
    }
}
