package org.example.knowledgehub.controller;


import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.ai.ChatRequest;
import org.example.knowledgehub.model.dto.ai.ConversationAddRequest;
import org.example.knowledgehub.model.dto.ai.ConversationDeleteRequest;
import org.example.knowledgehub.model.dto.ai.ConversationRenameRequest;
import org.example.knowledgehub.model.entity.ChatConversation;
import org.example.knowledgehub.model.entity.ChatMessage;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.service.ChatConversationService;
import org.example.knowledgehub.service.ChatMessageService;
import org.example.knowledgehub.service.UserService;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ai")
public class ChatConversationController {

    @Resource
    private ChatConversationService chatConversationService;

    @Resource
    private UserService userService;

    @Resource
    private ChatMessageService chatMessageService;


    /**
     * 创建会话
     * @param conversationAddRequest 创建会话请求
     * @param request 请求
     * @return 会话ID
     */
    @PostMapping("/add")
    public BaseResponse<Long> addChatConversation(@RequestBody ConversationAddRequest conversationAddRequest,
                                                  HttpServletRequest request){
        ThrowUtils.throwIf(conversationAddRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        Long chatConversationId = chatConversationService.createConversation(conversationAddRequest.getInitPrompt(), loginUser);
        return ResultUtils.success(chatConversationId);
    }

    /**
     * 用户与AI聊天
     * @param chatRequest dto
     * @param request http请求
     * @return 流式输出
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> chatWithAi(@RequestBody ChatRequest chatRequest,
                                                    HttpServletRequest request){
        ThrowUtils.throwIf(chatRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        // 调用对话服务
        Flux<String> chatStream = chatConversationService.chatWithAi(chatRequest.getConversationId(), chatRequest.getUserMessage(), loginUser);
        return chatStream
                .map(chunk -> {
                    //将内容包装成json对象，便于前端实时渲染markdown格式
                    Map<String, String> wrapper = Map.of("d", chunk);
                    String jsonData = JSONUtil.toJsonStr(wrapper);
                    return ServerSentEvent.<String>builder().data(jsonData).build();
                })
                .concatWith(Mono.just(
                        ServerSentEvent.<String>builder()
                                .event("done")
                                .data("[DONE]")
                                .build()
                ));
    }

    /**
     * 删除会话（仅当前用户和管理员才可删除会话）
     * @param deleteRequest 删除会话dto
     * @param request 请求
     * @return 是否成功
     */
    @PostMapping("/delete")
    public BaseResponse<Boolean> deleteByConversationId(@RequestBody ConversationDeleteRequest deleteRequest,
                                                        HttpServletRequest request){
        ThrowUtils.throwIf(deleteRequest == null, ErrorCode.PARAMS_ERROR);
        // 获取当前登录用户信息、会话信息
        User loginUser = userService.getLoginUser(request);
        Long conversationId = deleteRequest.getConversationId();
        // 判断当前会话是否存在
        ChatConversation chatConversation = chatConversationService.getById(conversationId);
        ThrowUtils.throwIf(chatConversation == null, ErrorCode.NOT_FOUND_ERROR, "会话不存在");
        // 判断当前用户是否为会话所有者 or 管理员
        if(!loginUser.getId().equals(chatConversation.getUserId()) && !loginUser.getRole().equals(UserConstant.ADMIN_ROLE)){
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        boolean result = chatConversationService.deleteConversationById(conversationId);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "操作失败！");
        return ResultUtils.success(true);
    }

    /**
     * 重命名会话
     * @param renameRequest 重命名会话dto
     * @param request 请求
     * @return 是否成功
     */
    @PostMapping("/conversation/rename")
    public BaseResponse<Boolean> renameConversation(@RequestBody ConversationRenameRequest renameRequest,
                                                    HttpServletRequest request) {
        ThrowUtils.throwIf(renameRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        boolean result = chatConversationService.renameConversation(
                renameRequest.getConversationId(),
                renameRequest.getTitle(),
                loginUser
        );
        return ResultUtils.success(result);
    }

    /**
     * 查询当前用户的会话列表
     * @param request 请求
     * @return 会话列表
     */
    @GetMapping("/conversation/list")
    public BaseResponse<List<ChatConversation>> listConversation(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        List<ChatConversation> result = chatConversationService.listConversationByUser(loginUser);
        return ResultUtils.success(result);
    }

    /**
     * 分页查询某个会话对话历史--游标查询
     * @param conversationId 会话ID
     * @param pageSize 分页大小
     * @param lastCreateTime 最后一条记录创建时间
     * @param request 请求
     * @return 对话分页历史
     */
    @GetMapping("/conversation/history/{conversationId}")
    public BaseResponse<Page<ChatMessage>> getChatHistoryByPage(@PathVariable Long conversationId,
                                                                @RequestParam(defaultValue = "10") int pageSize,
                                                                @RequestParam(required = false) LocalDateTime lastCreateTime,
                                                                HttpServletRequest request){
        User loginUser = userService.getLoginUser(request);
        Page<ChatMessage> result = chatMessageService.ChatHistoryByPage(conversationId, pageSize, lastCreateTime, loginUser);
        return ResultUtils.success(result);
    }
    

}
