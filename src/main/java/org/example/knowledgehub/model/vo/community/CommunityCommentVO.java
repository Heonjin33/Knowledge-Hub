package org.example.knowledgehub.model.vo.community;

import java.time.LocalDateTime;

/**
 * 评论公开响应。相关 ID 以字符串传输，{@code canDelete} 按当前登录账号计算。
 */
public record CommunityCommentVO(
        String id,
        String postId,
        String authorId,
        String authorNickname,
        String authorAvatar,
        String content,
        LocalDateTime createTime,
        boolean canDelete,
        long likeCount,
        boolean likedByMe
) {
}
