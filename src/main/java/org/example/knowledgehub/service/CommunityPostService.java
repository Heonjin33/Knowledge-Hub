package org.example.knowledgehub.service;

import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.entity.CommunityPostFormat;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentCreatedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentDeletedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentLikeVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentPageVO;
import org.example.knowledgehub.model.vo.community.CommunityPostDetailVO;
import org.example.knowledgehub.model.vo.community.CommunityPostLikeVO;
import org.example.knowledgehub.model.vo.community.CommunityPostListItemVO;
import org.example.knowledgehub.model.vo.community.CommunityPostViewVO;

/**
 * 动态广场的帖子管理与互动服务。
 */
public interface CommunityPostService {

    /**
     * 分页查询可见帖子。{@code mine} 以登录账号 ID 筛选作者。
     */
    PageVO<CommunityPostListItemVO> listPosts(User loginUser, String scope, int pageNum, int pageSize);

    /**
     * 读取未删除的帖子，并按当前账号计算操作权限。
     */
    CommunityPostDetailVO getPost(User loginUser, long postId);

    /**
     * 以登录账号为作者发布正文，返回新帖的详情。
     */
    CommunityPostDetailVO createPost(User loginUser, String content, CommunityPostFormat format, String title);

    /**
     * 校验作者身份后替换正文，并保留首次发布时间。
     */
    CommunityPostDetailVO updatePost(User loginUser, long postId, String content,
                                     CommunityPostFormat format, String title);

    /**
     * 由作者或平台教师删除帖子，并保留删除记录。
     */
    boolean deletePost(User loginUser, long postId);

    /**
     * 按最新或最热查询一页可见评论及该帖最热评论。
     * 父帖不存在或已删除时抛出资源不存在异常。
     */
    CommunityCommentPageVO listComments(User loginUser, long postId, int pageNum, int pageSize, boolean hot);

    /**
     * 在可见帖子下发布一级评论。同一事务内保存评论和评论数，返回新评论及更新后的总数。
     */
    CommunityCommentCreatedVO createComment(User loginUser, long postId, String content);

    /**
     * 由评论作者或平台教师逻辑删除指定帖子下的可见评论，返回更新后的评论数。
     * 保留首次删除的操作者和时间。
     */
    CommunityCommentDeletedVO deleteComment(User loginUser, long postId, long commentId);

    CommunityCommentLikeVO setCommentLiked(User loginUser, long postId, long commentId, boolean liked);

    /**
     * 将当前账号的点赞状态设置为 {@code liked}，并返回该状态及帖子点赞总数。
     * 只有实际新增或移除点赞记录时才调整总数。
     */
    CommunityPostLikeVO setLiked(User loginUser, long postId, boolean liked);

    /**
     * 为可见帖子增加一次详情阅览，返回本次更新后的累计值。调用方负责校验登录身份。
     */
    CommunityPostViewVO reportView(long postId);
}
