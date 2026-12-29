package org.example.knowledgehub.model.dto.community;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 发布帖子、编辑帖子和发表评论共用的请求体。
 * 保留正文的 JSON 类型，避免数字或布尔值在绑定时被当成字符串。
 */
public record CommunityPostWriteRequest(JsonNode content) {
}
