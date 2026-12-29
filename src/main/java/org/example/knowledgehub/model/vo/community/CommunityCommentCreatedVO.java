package org.example.knowledgehub.model.vo.community;

/** 发布成功后的新评论及该帖的可见评论总数。 */
public record CommunityCommentCreatedVO(CommunityCommentVO comment, long commentCount) {
}
