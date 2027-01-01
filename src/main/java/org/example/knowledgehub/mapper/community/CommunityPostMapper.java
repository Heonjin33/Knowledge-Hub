package org.example.knowledgehub.mapper.community;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.knowledgehub.model.entity.CommunityPost;
import org.example.knowledgehub.model.entity.CommunityPostFormat;

import java.util.List;

/**
 * 帖子、点赞记录及互动计数的读写。通用帖子查询由实体配置过滤软删除记录。
 */
@Mapper
public interface CommunityPostMapper extends BaseMapper<CommunityPost> {

    /** 读取可见文章的问答材料，同时保留格式用于区分短动态。 */
    @Select("""
            SELECT content_format, title, content
            FROM community_post
            WHERE id = #{postId} AND is_delete = 0
            """)
    CommunityPost selectAssistantSource(@Param("postId") long postId);

    /** 查询：在文章会话续问时读取仍可见帖子的格式。 */
    @Select("SELECT content_format FROM community_post WHERE id = #{postId} AND is_delete = 0")
    CommunityPostFormat selectAssistantFormat(@Param("postId") long postId);

    /**
     * 在编辑和互动事务中锁定可见帖子，与删帖操作按同一行锁协调。
     * 自定义 SQL 需要显式过滤已删除记录。
     */
    @Select("""
            SELECT id, author_id, content_format, comment_count, like_count
            FROM community_post
            WHERE id = #{postId} AND is_delete = 0
            FOR UPDATE
            """)
    CommunityPost selectActiveForUpdate(@Param("postId") long postId);

    /**
     * 批量查询账号已点赞的帖子 ID。调用方传入非空的帖子 ID 列表。
     */
    @Select("""
            <script>
            SELECT post_id
            FROM community_post_like
            WHERE user_id = #{userId} AND post_id IN
            <foreach collection="postIds" item="postId" open="(" separator="," close=")">
                #{postId}
            </foreach>
            </script>
            """)
    List<Long> selectLikedPostIds(@Param("userId") long userId, @Param("postIds") List<Long> postIds);

    /** 新增点赞记录，联合主键保证同一账号对同一帖子最多有一条记录。 */
    @Insert("""
            INSERT INTO community_post_like (post_id, user_id)
            VALUES (#{postId}, #{userId})
            """)
    int insertLike(@Param("postId") long postId, @Param("userId") long userId);

    /** 移除指定账号对该帖的点赞，返回实际删除的行数。 */
    @Delete("""
            DELETE FROM community_post_like
            WHERE post_id = #{postId} AND user_id = #{userId}
            """)
    int deleteLike(@Param("postId") long postId, @Param("userId") long userId);

    /**
     * 在发布或删除评论的事务内调整评论数。{@code delta} 为 {@code 1} 或 {@code -1}。
     * 显式设置 {@code update_time = update_time} 以保留帖子的正文编辑时间。
     */
    @Update("""
            UPDATE community_post
            SET comment_count = comment_count + #{delta}, update_time = update_time
            WHERE id = #{postId} AND is_delete = 0
            """)
    int adjustCommentCount(@Param("postId") long postId, @Param("delta") int delta);

    /**
     * 随点赞记录的新增或移除增减总数，并保留正文编辑时间。
     */
    @Update("""
            UPDATE community_post
            SET like_count = like_count + #{delta}, update_time = update_time
            WHERE id = #{postId} AND is_delete = 0
            """)
    int adjustLikeCount(@Param("postId") long postId, @Param("delta") int delta);

    /**
     * 原子增加一次阅览并保留正文编辑时间。返回 {@code 0} 表示帖子不存在或已软删除。
     */
    @Update("""
            UPDATE community_post
            SET view_count = view_count + 1, update_time = update_time
            WHERE id = #{postId} AND is_delete = 0
            """)
    int incrementViewCount(@Param("postId") long postId);

    /**
     * 在一次更新中校验权限并写入删除审计。已删除的行不再匹配，
     * 因此重复删除和并发删除都不会覆盖第一次成功操作的记录。
     */
    @Update("""
            UPDATE community_post
            SET is_delete = 1, deleted_by = #{operatorId}, delete_time = CURRENT_TIMESTAMP
            WHERE id = #{postId} AND is_delete = 0
              AND (author_id = #{operatorId} OR #{teacher} = TRUE)
            """)
    int markDeleted(@Param("postId") long postId, @Param("operatorId") long operatorId,
                    @Param("teacher") boolean teacher);
}
