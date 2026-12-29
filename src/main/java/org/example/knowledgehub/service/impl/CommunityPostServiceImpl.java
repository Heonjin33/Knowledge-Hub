package org.example.knowledgehub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.annotation.Resource;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.community.CommunityPostCommentMapper;
import org.example.knowledgehub.mapper.community.CommunityPostMapper;
import org.example.knowledgehub.model.entity.CommunityPost;
import org.example.knowledgehub.model.entity.CommunityPostComment;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentCreatedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentDeletedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentVO;
import org.example.knowledgehub.model.vo.community.CommunityPostLikeVO;
import org.example.knowledgehub.model.vo.community.CommunityPostVO;
import org.example.knowledgehub.model.vo.community.CommunityPostViewVO;
import org.example.knowledgehub.service.CommunityPostService;
import org.example.knowledgehub.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 负责动态广场的可见性查询、操作权限校验，以及帖子与互动的写入事务。
 */
@Service
public class CommunityPostServiceImpl implements CommunityPostService {

    private static final int MAX_POST_LENGTH = 1000;
    private static final int MAX_COMMENT_LENGTH = 500;

    @Resource
    private CommunityPostMapper communityPostMapper;

    @Resource
    private CommunityPostCommentMapper communityPostCommentMapper;

    @Resource
    private UserService userService;

    /**
     * 使用一致的筛选条件统计和读取分页记录，再批量补充作者资料及点赞状态。
     */
    @Override
    @Transactional(readOnly = true)
    public PageVO<CommunityPostVO> listPosts(User loginUser, String scope, int pageNum, int pageSize) {
        Long viewerId = loginUser.getId();
        LambdaQueryWrapper<CommunityPost> query = Wrappers.<CommunityPost>lambdaQuery()
                .eq("mine".equals(scope), CommunityPost::getAuthorId, viewerId);

        // 先统计，再追加排序和 LIMIT，避免把分页条件带入总数查询。
        long total = communityPostMapper.selectCount(query);
        long offset = (pageNum - 1L) * pageSize;
        long pages = total == 0 ? 0 : (total - 1) / pageSize + 1;
        if (offset >= total) {
            return new PageVO<>(List.of(), total, pageSize, pageNum, pages);
        }

        // 同一秒发布的帖子用 ID 打破排序并列。LIMIT 只使用已校验的数值。
        List<CommunityPost> posts = communityPostMapper.selectList(query
                .orderByDesc(CommunityPost::getCreateTime, CommunityPost::getId)
                .last("LIMIT " + offset + ", " + pageSize));
        if (posts.isEmpty()) {
            return new PageVO<>(List.of(), total, pageSize, pageNum, pages);
        }

        List<Long> authorIds = posts.stream().map(CommunityPost::getAuthorId).distinct().toList();
        Map<Long, User> authors = loadAuthorProfiles(authorIds);
        List<Long> postIds = posts.stream().map(CommunityPost::getId).toList();
        Set<Long> likedPostIds = Set.copyOf(communityPostMapper.selectLikedPostIds(viewerId, postIds));
        List<CommunityPostVO> records = posts.stream()
                .map(post -> toPostVO(post, authors.get(post.getAuthorId()), loginUser,
                        likedPostIds.contains(post.getId())))
                .toList();
        return new PageVO<>(records, total, pageSize, pageNum, pages);
    }

    /**
     * 详情与分页共用作者资料和操作权限的映射规则。
     */
    @Override
    @Transactional(readOnly = true)
    public CommunityPostVO getPost(User loginUser, long postId) {
        CommunityPost post = requireActivePost(communityPostMapper.selectById(postId));
        Long authorId = post.getAuthorId();
        User author = loadAuthorProfiles(List.of(authorId)).get(authorId);
        return toPostVO(post, author, loginUser, isLikedBy(postId, loginUser.getId()));
    }

    /**
     * 将登录账号作为作者写入新帖，并回读数据库生成的时间字段。
     */
    @Override
    @Transactional
    public CommunityPostVO createPost(User loginUser, String content) {
        CommunityPost post = new CommunityPost();
        post.setAuthorId(loginUser.getId());
        post.setContent(normalizeContent(content, MAX_POST_LENGTH));
        ThrowUtils.throwIf(communityPostMapper.insert(post) != 1, ErrorCode.SYSTEM_ERROR, "发布帖子失败");

        CommunityPost savedPost = requireActivePost(communityPostMapper.selectById(post.getId()));
        return toPostVO(savedPost, loginUser, loginUser, false);
    }

    /**
     * 在同一事务中锁定帖子、校验作者并更新正文。
     */
    @Override
    @Transactional
    public CommunityPostVO updatePost(User loginUser, long postId, String content) {
        String normalizedContent = normalizeContent(content, MAX_POST_LENGTH);
        CommunityPost post = requireActivePost(communityPostMapper.selectActiveForUpdate(postId));
        ThrowUtils.throwIf(!loginUser.getId().equals(post.getAuthorId()), ErrorCode.NO_AUTH_ERROR,
                "只有作者可以编辑帖子");
        if (!normalizedContent.equals(post.getContent())) {
            // 仅更新正文，发布时间保留，更新时间由数据库维护。
            int updated = communityPostMapper.update(Wrappers.<CommunityPost>lambdaUpdate()
                    .eq(CommunityPost::getId, postId)
                    .set(CommunityPost::getContent, normalizedContent));
            ThrowUtils.throwIf(updated != 1, ErrorCode.SYSTEM_ERROR, "编辑帖子失败");
            post = requireActivePost(communityPostMapper.selectById(postId));
        }
        return toPostVO(post, loginUser, loginUser, isLikedBy(postId, loginUser.getId()));
    }

    /**
     * 删除操作由数据库原子执行，仅在没有更新记录时判断失败原因。
     */
    @Override
    @Transactional
    public boolean deletePost(User loginUser, long postId) {
        if (communityPostMapper.markDeleted(postId, loginUser.getId(), isTeacher(loginUser)) == 1) {
            return true;
        }
        requireActivePost(communityPostMapper.selectById(postId));
        throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权删除该帖子");
    }

    /**
     * 先校验父帖可见性，再分页查询有效评论并批量加载作者的公开资料。
     */
    @Override
    @Transactional(readOnly = true)
    public PageVO<CommunityCommentVO> listComments(User loginUser, long postId, int pageNum, int pageSize) {
        requireActivePost(communityPostMapper.selectById(postId));
        LambdaQueryWrapper<CommunityPostComment> query = Wrappers.<CommunityPostComment>lambdaQuery()
                .eq(CommunityPostComment::getPostId, postId);
        // 统计和分页共用同一筛选条件，实体的逻辑删除配置负责排除已删评论。
        long total = communityPostCommentMapper.selectCount(query);
        long offset = (pageNum - 1L) * pageSize;
        long pages = total == 0 ? 0 : (total - 1) / pageSize + 1;
        if (offset >= total) {
            return new PageVO<>(List.of(), total, pageSize, pageNum, pages);
        }

        // 同一秒发布的评论按 ID 降序排列，保证分页顺序确定。
        List<CommunityPostComment> comments = communityPostCommentMapper.selectList(query
                .orderByDesc(CommunityPostComment::getCreateTime, CommunityPostComment::getId)
                .last("LIMIT " + offset + ", " + pageSize));
        if (comments.isEmpty()) {
            return new PageVO<>(List.of(), total, pageSize, pageNum, pages);
        }

        List<Long> authorIds = comments.stream().map(CommunityPostComment::getAuthorId).distinct().toList();
        Map<Long, User> authors = loadAuthorProfiles(authorIds);
        List<CommunityCommentVO> records = comments.stream()
                .map(comment -> toCommentVO(comment, authors.get(comment.getAuthorId()), loginUser))
                .toList();
        return new PageVO<>(records, total, pageSize, pageNum, pages);
    }

    /**
     * 锁定可见帖子后保存评论和评论数，任一写入失败时回滚整个事务。
     */
    @Override
    @Transactional
    public CommunityCommentCreatedVO createComment(User loginUser, long postId, String content) {
        String normalizedContent = normalizeContent(content, MAX_COMMENT_LENGTH);
        // 先锁父帖，使评论发布与并发删帖按同一行锁排队。
        CommunityPost post = requireActivePost(communityPostMapper.selectActiveForUpdate(postId));
        CommunityPostComment comment = new CommunityPostComment();
        comment.setPostId(postId);
        comment.setAuthorId(loginUser.getId());
        comment.setContent(normalizedContent);
        ThrowUtils.throwIf(communityPostCommentMapper.insert(comment) != 1, ErrorCode.SYSTEM_ERROR, "发布评论失败");
        ThrowUtils.throwIf(communityPostMapper.adjustCommentCount(postId, 1) != 1,
                ErrorCode.SYSTEM_ERROR, "更新评论数失败");

        // 回读数据库生成的发布时间。评论数由锁定时的总数加一得到。
        CommunityPostComment savedComment = communityPostCommentMapper.selectById(comment.getId());
        ThrowUtils.throwIf(savedComment == null, ErrorCode.SYSTEM_ERROR, "读取新评论失败");
        return new CommunityCommentCreatedVO(toCommentVO(savedComment, loginUser, loginUser), post.getCommentCount() + 1);
    }

    /**
     * 在父帖锁保护下校验评论归属和删除权限，并在同一事务写入删除审计和更新后的评论数。
     */
    @Override
    @Transactional
    public CommunityCommentDeletedVO deleteComment(User loginUser, long postId, long commentId) {
        CommunityPost post = requireActivePost(communityPostMapper.selectActiveForUpdate(postId));
        // 按帖子和评论 ID 定位有效评论，跨帖 ID 和已删评论均返回资源不存在。
        CommunityPostComment comment = communityPostCommentMapper.selectOne(Wrappers.<CommunityPostComment>lambdaQuery()
                .eq(CommunityPostComment::getId, commentId)
                .eq(CommunityPostComment::getPostId, postId));
        ThrowUtils.throwIf(comment == null, ErrorCode.NOT_FOUND_ERROR, "评论不存在或已删除");
        ThrowUtils.throwIf(!canDeleteComment(comment, loginUser), ErrorCode.NO_AUTH_ERROR, "无权删除该评论");

        // 软删除成功后才扣减计数，审计字段随软删除一并写入。
        ThrowUtils.throwIf(communityPostCommentMapper.markDeleted(postId, commentId, loginUser.getId()) != 1,
                ErrorCode.SYSTEM_ERROR, "删除评论失败");
        ThrowUtils.throwIf(communityPostMapper.adjustCommentCount(postId, -1) != 1,
                ErrorCode.SYSTEM_ERROR, "更新评论数失败");
        return new CommunityCommentDeletedVO(post.getCommentCount() - 1);
    }

    /**
     * 在同一事务内变更点赞记录与总数。相同目标状态的请求直接返回当前值。
     */
    @Override
    @Transactional
    public CommunityPostLikeVO setLiked(User loginUser, long postId, boolean liked) {
        // 同帖点赞请求先竞争父帖锁，读取点赞状态时可以看到前一请求已提交的结果。
        CommunityPost post = requireActivePost(communityPostMapper.selectActiveForUpdate(postId));
        long userId = loginUser.getId();
        if (isLikedBy(postId, userId) == liked) {
            return new CommunityPostLikeVO(liked, post.getLikeCount());
        }

        // 记录的实际变化决定计数增减，计数写入异常时点赞记录也随事务回滚。
        int changed = liked ? communityPostMapper.insertLike(postId, userId)
                : communityPostMapper.deleteLike(postId, userId);
        ThrowUtils.throwIf(changed != 1, ErrorCode.SYSTEM_ERROR, "更新点赞状态失败");
        int delta = liked ? 1 : -1;
        ThrowUtils.throwIf(communityPostMapper.adjustLikeCount(postId, delta) != 1,
                ErrorCode.SYSTEM_ERROR, "更新点赞数失败");
        return new CommunityPostLikeVO(liked, post.getLikeCount() + delta);
    }

    /**
     * 原子累加可见帖子的详情阅览次数。同一账号的多次成功上报逐次计入。
     */
    @Override
    @Transactional
    public CommunityPostViewVO reportView(long postId) {
        // 条件更新取得行锁，提交前读回计数可返回本次上报对应的累计值。
        ThrowUtils.throwIf(communityPostMapper.incrementViewCount(postId) == 0,
                ErrorCode.NOT_FOUND_ERROR, "帖子不存在或已删除");
        CommunityPost post = requireActivePost(communityPostMapper.selectById(postId));
        return new CommunityPostViewVO(post.getViewCount());
    }

    /**
     * 将不存在和逻辑删除的帖子统一返回为资源不存在。
     */
    private CommunityPost requireActivePost(CommunityPost post) {
        ThrowUtils.throwIf(post == null, ErrorCode.NOT_FOUND_ERROR, "帖子不存在或已删除");
        return post;
    }

    /**
     * 去除首尾空白后按 Unicode 码点计数，保留正文中的换行和空格。
     */
    private String normalizeContent(String content, int maxLength) {
        String message = "正文去除首尾空白后须为 1 到 " + maxLength + " 个字符";
        ThrowUtils.throwIf(content == null, ErrorCode.PARAMS_ERROR, message);
        int start = 0;
        int end = content.length();
        while (start < end && isWhitespace(content.charAt(start))) {
            start++;
        }
        while (end > start && isWhitespace(content.charAt(end - 1))) {
            end--;
        }
        int length = content.codePointCount(start, end);
        ThrowUtils.throwIf(length == 0 || length > maxLength, ErrorCode.PARAMS_ERROR, message);
        return content.substring(start, end);
    }

    /**
     * 兼顾换行、全角空格和复制粘贴时常见的不换行空格。
     */
    private boolean isWhitespace(char character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character) || character == '\u0085';
    }

    /**
     * 批量获取用于公开展示的作者资料。
     */
    private Map<Long, User> loadAuthorProfiles(List<Long> authorIds) {
        return userService.list(Wrappers.<User>lambdaQuery()
                        .select(User::getId, User::getNickname, User::getAvatar)
                        .in(User::getId, authorIds))
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
    }

    /** 查询指定账号的单帖点赞状态，复用列表的批量查询。 */
    private boolean isLikedBy(long postId, long userId) {
        return !communityPostMapper.selectLikedPostIds(userId, List.of(postId)).isEmpty();
    }

    /** 输出帖子字段，并根据当前账号计算前端可展示的操作。 */
    private CommunityPostVO toPostVO(CommunityPost post, User author, User viewer, boolean likedByMe) {
        CommunityPostVO vo = new CommunityPostVO();
        vo.setId(post.getId().toString());
        vo.setAuthorId(post.getAuthorId().toString());
        vo.setAuthorNickname(author == null ? null : author.getNickname());
        vo.setAuthorAvatar(author == null ? null : author.getAvatar());
        vo.setContent(post.getContent());
        vo.setCreateTime(post.getCreateTime());
        vo.setUpdateTime(post.getUpdateTime());
        vo.setCommentCount(post.getCommentCount());
        vo.setLikeCount(post.getLikeCount());
        vo.setViewCount(post.getViewCount());
        vo.setLikedByMe(likedByMe);

        boolean owner = viewer.getId().equals(post.getAuthorId());
        vo.setCanEdit(owner);
        vo.setCanDelete(owner || isTeacher(viewer));
        return vo;
    }

    /** 映射公开评论内容和作者资料，删除权限按当前访问者计算。 */
    private CommunityCommentVO toCommentVO(CommunityPostComment comment, User author, User viewer) {
        return new CommunityCommentVO(comment.getId().toString(), comment.getPostId().toString(),
                comment.getAuthorId().toString(), author == null ? null : author.getNickname(),
                author == null ? null : author.getAvatar(), comment.getContent(), comment.getCreateTime(),
                canDeleteComment(comment, viewer));
    }

    /** 评论作者和平台教师均可删除评论。 */
    private boolean canDeleteComment(CommunityPostComment comment, User viewer) {
        return viewer.getId().equals(comment.getAuthorId()) || isTeacher(viewer);
    }

    /** 广场管理权限依据平台账号角色判断。 */
    private boolean isTeacher(User user) {
        return UserConstant.TEACHER_ROLE.equals(user.getRole());
    }
}
