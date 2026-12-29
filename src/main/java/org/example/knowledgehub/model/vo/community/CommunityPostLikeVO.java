package org.example.knowledgehub.model.vo.community;

/** 点赞状态更新后，当前账号的点赞状态及该帖的点赞总数。 */
public record CommunityPostLikeVO(boolean likedByMe, long likeCount) {
}
