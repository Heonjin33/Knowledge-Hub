package org.example.knowledgehub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.annotation.Resource;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.community.CommunityPostCommentMapper;
import org.example.knowledgehub.mapper.community.CommunityPostImageMapper;
import org.example.knowledgehub.mapper.community.CommunityPostMapper;
import org.example.knowledgehub.model.entity.CommunityPost;
import org.example.knowledgehub.model.entity.CommunityPostComment;
import org.example.knowledgehub.model.entity.CommunityPostFormat;
import org.example.knowledgehub.model.entity.CommunityPostImage;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentCreatedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentDeletedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentLikeVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentPageVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentVO;
import org.example.knowledgehub.model.vo.community.CommunityPostDetailVO;
import org.example.knowledgehub.model.vo.community.CommunityPostLikeVO;
import org.example.knowledgehub.model.vo.community.CommunityPostListItemVO;
import org.example.knowledgehub.model.vo.community.CommunityPostVO;
import org.example.knowledgehub.model.vo.community.CommunityPostViewVO;
import org.example.knowledgehub.model.vo.community.CommunityTopCommentVO;
import org.example.knowledgehub.service.CommunityPostService;
import org.example.knowledgehub.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 负责动态广场的可见性查询、操作权限校验，以及帖子与互动的写入事务。
 */
@Service
public class CommunityPostServiceImpl implements CommunityPostService {

    private static final int MAX_COMMENT_LENGTH = 500;

    @Resource
    private CommunityPostMapper communityPostMapper;

    @Resource
    private CommunityPostCommentMapper communityPostCommentMapper;

    @Resource
    private CommunityPostImageMapper communityPostImageMapper;

    @Resource
    private UserService userService;

    /**
     * 使用一致的筛选条件统计和读取分页记录，再批量补充作者资料及点赞状态。
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageVO<CommunityPostListItemVO> listPosts(User loginUser, String scope, int pageNum, int pageSize) {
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
                .select(CommunityPost::getId, CommunityPost::getAuthorId, CommunityPost::getContentFormat,
                        CommunityPost::getTitle, CommunityPost::getSummary, CommunityPost::getCreateTime,
                        CommunityPost::getUpdateTime, CommunityPost::getCommentCount, CommunityPost::getLikeCount,
                        CommunityPost::getViewCount)
                .orderByDesc(CommunityPost::getCreateTime, CommunityPost::getId)
                .last("LIMIT " + offset + ", " + pageSize));
        if (posts.isEmpty()) {
            return new PageVO<>(List.of(), total, pageSize, pageNum, pages);
        }

        List<Long> postIds = posts.stream().map(CommunityPost::getId).toList();
        Map<Long, CommunityPostComment> topComments = communityPostCommentMapper.selectTopComments(postIds).stream()
                .collect(Collectors.toMap(CommunityPostComment::getPostId, Function.identity()));
        List<Long> authorIds = Stream.concat(posts.stream().map(CommunityPost::getAuthorId),
                topComments.values().stream().map(CommunityPostComment::getAuthorId)).distinct().toList();
        Map<Long, User> authors = loadAuthorProfiles(authorIds);
        Set<Long> likedPostIds = Set.copyOf(communityPostMapper.selectLikedPostIds(viewerId, postIds));
        List<CommunityPostListItemVO> records = posts.stream()
                .map(post -> {
                    var item = new CommunityPostListItemVO();
                    fillPostVO(item, post, authors.get(post.getAuthorId()), loginUser, likedPostIds.contains(post.getId()));
                    item.setTopComment(toTopCommentVO(topComments.get(post.getId()), authors));
                    return item;
                })
                .toList();
        return new PageVO<>(records, total, pageSize, pageNum, pages);
    }

    /**
     * 详情与分页共用作者资料和操作权限的映射规则。
     */
    @Override
    @Transactional(readOnly = true)
    public CommunityPostDetailVO getPost(User loginUser, long postId) {
        CommunityPost post = requireActivePost(communityPostMapper.selectById(postId));
        Long authorId = post.getAuthorId();
        User author = loadAuthorProfiles(List.of(authorId)).get(authorId);
        return toDetailVO(post, author, loginUser, isLikedBy(postId, loginUser.getId()));
    }

    /**
     * 将登录账号作为作者写入新帖，并回读数据库生成的时间字段。
     */
    @Override
    @Transactional
    public CommunityPostDetailVO createPost(User loginUser, String content, CommunityPostFormat format, String title) {
        CommunityPostFormat effectiveFormat = format == null ? CommunityPostFormat.PLAIN : format;
        CommunityPostContent article = CommunityPostContent.from(effectiveFormat, title, content);
        CommunityPost post = new CommunityPost();
        post.setAuthorId(loginUser.getId());
        post.setContentFormat(effectiveFormat);
        post.setContent(article.content());
        post.setTitle(article.title());
        post.setSummary(article.summary());
        ThrowUtils.throwIf(communityPostMapper.insert(post) != 1, ErrorCode.SYSTEM_ERROR, "发布帖子失败");
        if (effectiveFormat == CommunityPostFormat.MARKDOWN) {
            updateImages(post.getId(), loginUser.getId(), article.imageIds());
        }

        CommunityPost savedPost = requireActivePost(communityPostMapper.selectById(post.getId()));
        return toDetailVO(savedPost, loginUser, loginUser, false);
    }

    /**
     * 在同一事务中锁定帖子、校验作者并更新正文。
     */
    @Override
    @Transactional
    public CommunityPostDetailVO updatePost(User loginUser, long postId, String content,
                                            CommunityPostFormat format, String title) {
        CommunityPost post = requireActivePost(communityPostMapper.selectActiveForUpdate(postId));
        ThrowUtils.throwIf(!loginUser.getId().equals(post.getAuthorId()), ErrorCode.NO_AUTH_ERROR,
                "只有作者可以编辑帖子");
        CommunityPostFormat effectiveFormat = post.getContentFormat();
        ThrowUtils.throwIf(format != null && format != effectiveFormat, ErrorCode.PARAMS_ERROR,
                "编辑时不可更改正文格式");
        CommunityPostContent article = CommunityPostContent.from(effectiveFormat, title, content);
        post = requireActivePost(communityPostMapper.selectById(postId));
        if (effectiveFormat == CommunityPostFormat.MARKDOWN) {
            updateImages(postId, loginUser.getId(), article.imageIds());
        }
        if (!article.content().equals(post.getContent()) || !Objects.equals(article.title(), post.getTitle())) {
            int updated = communityPostMapper.update(Wrappers.<CommunityPost>lambdaUpdate()
                    .eq(CommunityPost::getId, postId)
                    .set(CommunityPost::getContent, article.content())
                    .set(CommunityPost::getTitle, article.title())
                    .set(CommunityPost::getSummary, article.summary()));
            ThrowUtils.throwIf(updated != 1, ErrorCode.SYSTEM_ERROR, "编辑帖子失败");
            post = requireActivePost(communityPostMapper.selectById(postId));
        }
        return toDetailVO(post, loginUser, loginUser, isLikedBy(postId, loginUser.getId()));
    }

    /**
     * 删除操作由数据库原子执行，仅在没有更新记录时判断失败原因。
     */
    @Override
    @Transactional
    public boolean deletePost(User loginUser, long postId) {
        if (communityPostMapper.markDeleted(postId, loginUser.getId(), isTeacher(loginUser)) == 1) {
            communityPostImageMapper.retireOmitted(postId, Set.of());
            return true;
        }
        requireActivePost(communityPostMapper.selectById(postId));
        throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权删除该帖子");
    }

    /**
     * 先校验父帖可见性，再分页查询有效评论并批量加载作者的公开资料。
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CommunityCommentPageVO listComments(User loginUser, long postId, int pageNum, int pageSize, boolean hot) {
        requireActivePost(communityPostMapper.selectOne(Wrappers.<CommunityPost>lambdaQuery()
                .select(CommunityPost::getId).eq(CommunityPost::getId, postId)));
        LambdaQueryWrapper<CommunityPostComment> query = Wrappers.<CommunityPostComment>lambdaQuery()
                .eq(CommunityPostComment::getPostId, postId);
        // 统计和分页共用同一筛选条件，实体的逻辑删除配置负责排除已删评论。
        long total = communityPostCommentMapper.selectCount(query);
        long offset = (pageNum - 1L) * pageSize;
        long pages = total == 0 ? 0 : (total - 1) / pageSize + 1;
        if (total == 0) {
            return new CommunityCommentPageVO(List.of(), 0, pageSize, pageNum, 0, null);
        }
        CommunityPostComment top = communityPostCommentMapper.selectTopComments(List.of(postId)).getFirst();
        var sortedQuery = hot
                ? query.orderByDesc(CommunityPostComment::getLikeCount)
                       .orderByAsc(CommunityPostComment::getCreateTime, CommunityPostComment::getId)
                : query.orderByDesc(CommunityPostComment::getCreateTime, CommunityPostComment::getId);
        List<CommunityPostComment> comments = offset >= total ? List.of()
                : communityPostCommentMapper.selectList(sortedQuery.last("LIMIT " + offset + ", " + pageSize));
        List<Long> authorIds = Stream.concat(Stream.of(top), comments.stream())
                .map(CommunityPostComment::getAuthorId).distinct().toList();
        Map<Long, User> authors = loadAuthorProfiles(authorIds);
        Set<Long> likedIds = comments.isEmpty() ? Set.of()
                : Set.copyOf(communityPostCommentMapper.selectLikedCommentIds(loginUser.getId(),
                        comments.stream().map(CommunityPostComment::getId).toList()));
        List<CommunityCommentVO> records = comments.stream()
                .map(comment -> toCommentVO(comment, authors.get(comment.getAuthorId()), loginUser,
                        likedIds.contains(comment.getId())))
                .toList();
        return new CommunityCommentPageVO(records, total, pageSize, pageNum, pages, toTopCommentVO(top, authors));
    }

    /**
     * 锁定可见帖子后保存评论和评论数，任一写入失败时回滚整个事务。
     */
    @Override
    @Transactional
    public CommunityCommentCreatedVO createComment(User loginUser, long postId, String content) {
        String normalizedContent = CommunityPostContent.normalizePlain(content, MAX_COMMENT_LENGTH);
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
        return new CommunityCommentCreatedVO(toCommentVO(savedComment, loginUser, loginUser, false),
                post.getCommentCount() + 1);
    }

    /**
     * 在父帖锁保护下校验评论归属和删除权限，并在同一事务写入删除审计和更新后的评论数。
     */
    @Override
    @Transactional
    public CommunityCommentDeletedVO deleteComment(User loginUser, long postId, long commentId) {
        CommunityPost post = requireActivePost(communityPostMapper.selectActiveForUpdate(postId));
        // 按帖子和评论 ID 定位有效评论，跨帖 ID 和已删评论均返回资源不存在。
        CommunityPostComment comment = requireComment(postId, commentId);
        ThrowUtils.throwIf(!canDeleteComment(comment, loginUser), ErrorCode.NO_AUTH_ERROR, "无权删除该评论");

        // 软删除成功后才扣减计数，审计字段随软删除一并写入。
        ThrowUtils.throwIf(communityPostCommentMapper.markDeleted(postId, commentId, loginUser.getId()) != 1,
                ErrorCode.SYSTEM_ERROR, "删除评论失败");
        ThrowUtils.throwIf(communityPostMapper.adjustCommentCount(postId, -1) != 1,
                ErrorCode.SYSTEM_ERROR, "更新评论数失败");
        return new CommunityCommentDeletedVO(post.getCommentCount() - 1);
    }

    @Override
    @Transactional
    public CommunityCommentLikeVO setCommentLiked(User loginUser, long postId, long commentId, boolean liked) {
        requireActivePost(communityPostMapper.selectActiveForUpdate(postId));
        CommunityPostComment comment = requireComment(postId, commentId);
        long userId = loginUser.getId();
        boolean alreadyLiked = !communityPostCommentMapper.selectLikedCommentIds(userId, List.of(commentId)).isEmpty();
        if (alreadyLiked == liked) {
            return new CommunityCommentLikeVO(liked, comment.getLikeCount());
        }

        int changed = liked ? communityPostCommentMapper.insertLike(commentId, userId)
                : communityPostCommentMapper.deleteLike(commentId, userId);
        ThrowUtils.throwIf(changed != 1, ErrorCode.SYSTEM_ERROR, "更新评论点赞状态失败");
        int delta = liked ? 1 : -1;
        ThrowUtils.throwIf(communityPostCommentMapper.adjustLikeCount(commentId, delta) != 1,
                ErrorCode.SYSTEM_ERROR, "更新评论点赞数失败");
        return new CommunityCommentLikeVO(liked, comment.getLikeCount() + delta);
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

    private CommunityPostComment requireComment(long postId, long commentId) {
        CommunityPostComment comment = communityPostCommentMapper.selectOne(Wrappers.<CommunityPostComment>lambdaQuery()
                .eq(CommunityPostComment::getId, commentId)
                .eq(CommunityPostComment::getPostId, postId));
        ThrowUtils.throwIf(comment == null, ErrorCode.NOT_FOUND_ERROR, "评论不存在或已删除");
        return comment;
    }

    private void updateImages(long postId, long ownerId, Set<Long> retainedIds) {
        if (!retainedIds.isEmpty()) {
            List<CommunityPostImage> images = communityPostImageMapper.lockAttachable(ownerId, postId, retainedIds);
            ThrowUtils.throwIf(images.size() != retainedIds.size(), ErrorCode.PARAMS_ERROR,
                    "正文含有不可用的图片，请移除该图片或重新上传");
            List<Long> pendingIds = images.stream()
                    .filter(image -> image.getStatus() == CommunityPostImage.Status.PENDING)
                    .map(CommunityPostImage::getId).toList();
            if (!pendingIds.isEmpty()) {
                ThrowUtils.throwIf(communityPostImageMapper.attachPending(postId, pendingIds) != pendingIds.size(),
                        ErrorCode.SYSTEM_ERROR, "保存图片归属失败");
            }
        }
        communityPostImageMapper.retireOmitted(postId, retainedIds);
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
    private CommunityPostDetailVO toDetailVO(CommunityPost post, User author, User viewer, boolean likedByMe) {
        var vo = new CommunityPostDetailVO();
        fillPostVO(vo, post, author, viewer, likedByMe);
        vo.setContent(post.getContent());
        return vo;
    }

    private void fillPostVO(CommunityPostVO vo, CommunityPost post, User author, User viewer, boolean likedByMe) {
        vo.setId(post.getId().toString());
        vo.setAuthorId(post.getAuthorId().toString());
        vo.setAuthorNickname(author == null ? null : author.getNickname());
        vo.setAuthorAvatar(author == null ? null : author.getAvatar());
        vo.setContentFormat(post.getContentFormat());
        vo.setTitle(post.getTitle());
        vo.setSummary(post.getSummary());
        vo.setCreateTime(post.getCreateTime());
        vo.setUpdateTime(post.getUpdateTime());
        vo.setCommentCount(post.getCommentCount());
        vo.setLikeCount(post.getLikeCount());
        vo.setViewCount(post.getViewCount());
        vo.setLikedByMe(likedByMe);

        boolean owner = viewer.getId().equals(post.getAuthorId());
        vo.setCanEdit(owner);
        vo.setCanDelete(owner || isTeacher(viewer));
    }

    /** 映射公开评论内容和作者资料，删除权限按当前访问者计算。 */
    private CommunityCommentVO toCommentVO(CommunityPostComment comment, User author, User viewer, boolean likedByMe) {
        return new CommunityCommentVO(comment.getId().toString(), comment.getPostId().toString(),
                comment.getAuthorId().toString(), author == null ? null : author.getNickname(),
                author == null ? null : author.getAvatar(), comment.getContent(), comment.getCreateTime(),
                canDeleteComment(comment, viewer), comment.getLikeCount(), likedByMe);
    }

    private CommunityTopCommentVO toTopCommentVO(CommunityPostComment comment, Map<Long, User> authors) {
        if (comment == null) {
            return null;
        }
        User author = authors.get(comment.getAuthorId());
        return new CommunityTopCommentVO(comment.getId().toString(), author == null ? null : author.getNickname(),
                comment.getContent());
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
