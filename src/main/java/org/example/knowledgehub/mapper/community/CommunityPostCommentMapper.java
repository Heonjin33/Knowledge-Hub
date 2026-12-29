package org.example.knowledgehub.mapper.community;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.example.knowledgehub.model.entity.CommunityPostComment;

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
}
