package org.example.knowledgehub.mapper.community;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.knowledgehub.model.entity.CommunityPost;

/**
 * 帖子读写。通用查询由实体的逻辑删除配置过滤已删除记录。
 */
@Mapper
public interface CommunityPostMapper extends BaseMapper<CommunityPost> {

    /**
     * 在编辑事务内锁定可见帖子，避免读出旧数据后覆盖并发删除结果。
     * 自定义 SQL 需要显式过滤已删除记录。
     */
    @Select("""
            SELECT id, author_id, content, create_time, update_time
            FROM community_post
            WHERE id = #{postId} AND is_delete = 0
            FOR UPDATE
            """)
    CommunityPost selectActiveForUpdate(@Param("postId") long postId);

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
