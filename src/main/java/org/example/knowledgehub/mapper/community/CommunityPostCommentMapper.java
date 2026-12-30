package org.example.knowledgehub.mapper.community;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.knowledgehub.model.entity.CommunityPostComment;

import java.util.List;

/** 评论读写。通用查询由实体配置过滤已软删除的评论。 */
@Mapper
public interface CommunityPostCommentMapper extends BaseMapper<CommunityPostComment> {

    /**
     * 软删除指定帖子下仍可见的评论，并记录删除人和数据库时间。
     * 业务层持有父帖锁并校验删除权限后调用，重复执行保留首次删除审计。
     */
    @Update("""
            UPDATE community_post_comment
            SET is_delete = 1, deleted_by = #{operatorId}, delete_time = CURRENT_TIMESTAMP
            WHERE id = #{commentId} AND post_id = #{postId} AND is_delete = 0
            """)
    int markDeleted(@Param("postId") long postId, @Param("commentId") long commentId,
                    @Param("operatorId") long operatorId);

    @Select("""
            <script>
            SELECT c.id, c.post_id, c.author_id, c.content
            FROM community_post p
            JOIN community_post_comment c ON c.id = (
                SELECT candidate.id FROM community_post_comment candidate
                WHERE candidate.post_id = p.id AND candidate.is_delete = 0
                ORDER BY candidate.like_count DESC, candidate.create_time ASC, candidate.id ASC
                LIMIT 1
            )
            WHERE p.is_delete = 0 AND p.id IN
            <foreach collection="postIds" item="postId" open="(" separator="," close=")">#{postId}</foreach>
            </script>
            """)
    List<CommunityPostComment> selectTopComments(@Param("postIds") List<Long> postIds);

    @Select("""
            <script>
            SELECT comment_id FROM community_post_comment_like
            WHERE user_id = #{userId} AND comment_id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Long> selectLikedCommentIds(@Param("userId") long userId, @Param("ids") List<Long> ids);

    @Insert("""
            INSERT INTO community_post_comment_like (comment_id, user_id)
            VALUES (#{commentId}, #{userId})
            """)
    int insertLike(@Param("commentId") long commentId, @Param("userId") long userId);

    @Delete("""
            DELETE FROM community_post_comment_like
            WHERE comment_id = #{commentId} AND user_id = #{userId}
            """)
    int deleteLike(@Param("commentId") long commentId, @Param("userId") long userId);

    @Update("""
            UPDATE community_post_comment
            SET like_count = like_count + #{delta}
            WHERE id = #{commentId} AND is_delete = 0
            """)
    int adjustLikeCount(@Param("commentId") long commentId, @Param("delta") int delta);
}
