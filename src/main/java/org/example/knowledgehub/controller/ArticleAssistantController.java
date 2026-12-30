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
import org.example.knowledgehub.service.UserService;
import org.example.knowledgehub.service.impl.ArticleAssistantService;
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

    @PostMapping(value = "/community/posts/{postId}/assistant/stream", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Flux<ServerSentEvent<String>>> answer(@PathVariable("postId") String pathId, @RequestBody JsonNode body,
                                                                HttpServletRequest request) {
        userService.getLoginUser(request);
        long postId = parsePostId(pathId);
        ThrowUtils.throwIf(!body.isObject(), ErrorCode.PARAMS_ERROR, "请求体必须是有效的 JSON 对象");

        Flux<ServerSentEvent<String>> events = articleAssistantService
                .answer(postId, readText(body, "question"), readText(body, "selectedText"))
                .map(chunk -> ServerSentEvent.builder(JSONUtil.toJsonStr(Map.of("d", chunk))).build())
                .concatWith(Mono.just(ServerSentEvent.builder("[DONE]").event("done").build()))
                .onErrorResume(error -> {
                    log.warn("文章助手生成失败 | postId={} | type={}", postId, error.getClass().getSimpleName());
                    String payload = JSONUtil.toJsonStr(Map.of("code", ErrorCode.SYSTEM_ERROR.getCode(),
                            "message", GENERATION_ERROR));
                    return Mono.just(ServerSentEvent.builder(payload).event("error").build());
                });
        return ResponseEntity.ok().contentType(SSE_UTF8)
                .header("Cache-Control", "no-store").header("X-Accel-Buffering", "no").body(events);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BaseResponse<?>> invalidInput() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求体或文章 ID 无效"));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<BaseResponse<?>> businessError(BusinessException error) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(ResultUtils.error(error.getCode(), error.getMessage()));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<BaseResponse<?>> unavailable(RuntimeException error) {
        log.warn("读取文章问答上下文失败 | type={}", error.getClass().getSimpleName());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(ResultUtils.error(ErrorCode.SYSTEM_ERROR, GENERATION_ERROR));
    }

    private long parsePostId(String value) {
        String message = "postId 必须是有效的正整数";
        ThrowUtils.throwIf(!value.matches("[0-9]+"), ErrorCode.PARAMS_ERROR, message);
        try {
            long postId = Long.parseLong(value);
            ThrowUtils.throwIf(postId <= 0, ErrorCode.PARAMS_ERROR, message);
            return postId;
        } catch (NumberFormatException error) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, message);
        }
    }

    private String readText(JsonNode body, String field) {
        JsonNode value = body.path(field);
        ThrowUtils.throwIf(!value.isMissingNode() && !value.isNull() && !value.isTextual(),
                ErrorCode.PARAMS_ERROR, field + " 必须是字符串");
        return value.textValue();
    }
}
