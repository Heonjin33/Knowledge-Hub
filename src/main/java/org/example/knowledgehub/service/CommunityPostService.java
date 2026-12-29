package org.example.knowledgehub.service;

import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.model.vo.community.CommunityPostVO;

/**
 * 动态广场的帖子读取、发布和管理服务。
 */
public interface CommunityPostService {

    /**
     * 分页查询可见帖子。{@code mine} 以登录账号 ID 筛选作者。
     */
    PageVO<CommunityPostVO> listPosts(User loginUser, String scope, int pageNum, int pageSize);

    /**
     * 读取未删除的帖子，并按当前账号计算操作权限。
     */
    CommunityPostVO getPost(User loginUser, long postId);

    /**
     * 以登录账号为作者发布正文，返回新帖的详情。
     */
    CommunityPostVO createPost(User loginUser, String content);

    /**
     * 校验作者身份后替换正文，并保留首次发布时间。
     */
    CommunityPostVO updatePost(User loginUser, long postId, String content);

    /**
     * 由作者或平台教师删除帖子，并保留删除记录。
     */
    boolean deletePost(User loginUser, long postId);
}
