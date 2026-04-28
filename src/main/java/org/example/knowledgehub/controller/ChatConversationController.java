package org.example.knowledgehub.controller;


import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.ai.ChatRequest;
import org.example.knowledgehub.service.ChatConversationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai")
public class ChatConversationController {

    @Resource
    private ChatConversationService chatConversationService;


    /**
     * 创建会话
     * @param chatRequest 创建会话请求
     * @param request 请求
     * @return 会话ID
     */
    @PostMapping("/add")
    public BaseResponse<Long> addChatConversation(@RequestBody ChatRequest chatRequest,
                                                  HttpServletRequest request){
        ThrowUtils.throwIf(chatRequest == null, ErrorCode.PARAMS_ERROR);
        Long chatConversationId = chatConversationService.createConversation(chatRequest, request);
        return ResultUtils.success(chatConversationId);
    }

}
