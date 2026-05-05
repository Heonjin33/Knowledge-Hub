package org.example.knowledgehub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import org.example.knowledgehub.model.dto.rag.RagSearchTestRequest;
import org.example.knowledgehub.model.entity.RagDocument;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.rag.RagDocumentVO;
import org.example.knowledgehub.model.vo.rag.RagSearchMatchVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * RAG 知识文档服务。
 * <p>
 * 负责管理员知识文档上传、文档列表查询、向量入库以及召回测试。
 */
public interface RagDocumentService extends IService<RagDocument> {

    /**
     * 上传知识文档并记录元信息。
     *
     * @param file      管理员上传的 docx 文件
     * @param loginUser 当前登录管理员
     * @return 知识文档展示对象
     */
    RagDocumentVO uploadDocument(MultipartFile file, User loginUser);

    /**
     * 查询所有知识文档。
     *
     * @return 知识文档列表
     */
    List<RagDocumentVO> listDocuments();

    /**
     * 将指定知识文档解析、切片、向量化并写入 Qdrant。
     *
     * @param documentId 知识文档 ID
     * @return 入库后的知识文档展示对象
     */
    RagDocumentVO ingestDocument(Long documentId);

    /**
     * 测试某个问题在当前向量库中的召回效果。
     *
     * @param request 召回测试请求
     * @return 召回片段列表
     */
    List<RagSearchMatchVO> searchTest(RagSearchTestRequest request);
}
