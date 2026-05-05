package org.example.knowledgehub.controller;

import jakarta.annotation.Resource;
import org.example.knowledgehub.annotation.AuthCheck;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.model.dto.rag.RagSearchTestRequest;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.rag.RagDocumentVO;
import org.example.knowledgehub.model.vo.rag.RagSearchMatchVO;
import org.example.knowledgehub.service.RagDocumentService;
import org.example.knowledgehub.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 管理员 RAG 知识库控制器。
 * <p>
 * 提供知识文档上传、文档列表、指定文档入库和召回测试接口，仅管理员可访问。
 */
@RestController
@RequestMapping("/admin/rag")
public class RagAdminController {

    @Resource
    private RagDocumentService ragDocumentService;

    @Resource
    private UserService userService;

    /**
     * 上传知识文档。
     *
     * @param file    docx 知识文档
     * @param request HTTP 请求，用于获取当前登录管理员
     * @return 上传后的知识文档信息
     */
    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<RagDocumentVO> uploadDocument(@RequestPart("file") MultipartFile file,
                                                      HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(ragDocumentService.uploadDocument(file, loginUser));
    }

    /**
     * 查询知识文档列表。
     *
     * @return 知识文档列表
     */
    @GetMapping("/documents/list")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<List<RagDocumentVO>> listDocuments() {
        return ResultUtils.success(ragDocumentService.listDocuments());
    }

    /**
     * 将指定知识文档写入向量库。
     *
     * @param documentId 知识文档 ID
     * @return 入库后的知识文档信息
     */
    @PostMapping("/documents/{documentId}/ingest")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<RagDocumentVO> ingestDocument(@PathVariable Long documentId) {
        return ResultUtils.success(ragDocumentService.ingestDocument(documentId));
    }

    /**
     * 测试知识库召回效果。
     *
     * @param request 测试问题、召回数量和最低相似度
     * @return 被召回的知识片段
     */
    @PostMapping("/search-test")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<List<RagSearchMatchVO>> searchTest(@RequestBody RagSearchTestRequest request) {
        return ResultUtils.success(ragDocumentService.searchTest(request));
    }
}
