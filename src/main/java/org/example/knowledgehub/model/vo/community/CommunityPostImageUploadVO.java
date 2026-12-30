package org.example.knowledgehub.model.vo.community;

import java.time.LocalDateTime;

public record CommunityPostImageUploadVO(String imageId, String url, LocalDateTime expireTime) {
}
