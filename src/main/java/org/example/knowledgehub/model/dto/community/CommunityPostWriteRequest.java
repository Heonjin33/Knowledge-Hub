package org.example.knowledgehub.model.dto.community;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 发布帖子、编辑帖子和发表评论共用的请求体。
 * 保留字段的 JSON 类型，并区分缺省与显式 null。
 */
public record CommunityPostWriteRequest(JsonNode content, JsonNode contentFormat, JsonNode title) {
}
