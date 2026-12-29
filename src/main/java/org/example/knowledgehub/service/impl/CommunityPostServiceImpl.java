package org.example.knowledgehub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.annotation.Resource;
import org.example.knowledgehub.constant.UserConstant;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.community.CommunityPostMapper;
import org.example.knowledgehub.model.entity.CommunityPost;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.model.vo.community.CommunityPostVO;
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
 * 负责可见性查询、帖子的写入事务和作者权限校验。
 */
@Service
public class CommunityPostServiceImpl implements CommunityPostService {

    private static final int MAX_CONTENT_LENGTH = 1000;

    @Resource
    private CommunityPostMapper communityPostMapper;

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
        post.setContent(normalizeContent(content));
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
        String normalizedContent = normalizeContent(content);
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
     * 将不存在和逻辑删除的帖子统一返回为资源不存在。
     */
    private CommunityPost requireActivePost(CommunityPost post) {
        ThrowUtils.throwIf(post == null, ErrorCode.NOT_FOUND_ERROR, "帖子不存在或已删除");
        return post;
    }

    /**
     * 去除首尾空白后按 Unicode 码点计数，保留正文中的换行和空格。
     */
    private String normalizeContent(String content) {
        String message = "正文去除首尾空白后须为 1 到 " + MAX_CONTENT_LENGTH + " 个字符";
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
        ThrowUtils.throwIf(length == 0 || length > MAX_CONTENT_LENGTH, ErrorCode.PARAMS_ERROR, message);
        return content.substring(start, end);
    }

    /**
     * 兼顾换行、全角空格和复制粘贴时常见的不换行空格。
     */
    private boolean isWhitespace(char character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character) || character == '\u0085';
    }

    /**
     * 批量获取用于公开展示的用户资料，避免逐帖查询作者。
     */
    private Map<Long, User> loadAuthorProfiles(List<Long> authorIds) {
        return userService.list(Wrappers.<User>lambdaQuery()
                        .select(User::getId, User::getNickname, User::getAvatar)
                        .in(User::getId, authorIds))
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
    }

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

    /**
     * 全站删帖权限取决于平台教师角色。
     */
    private boolean isTeacher(User user) {
        return UserConstant.TEACHER_ROLE.equals(user.getRole());
    }
}
