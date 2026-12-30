package org.example.knowledgehub.mapper.community;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.knowledgehub.model.entity.CommunityPostImage;

import java.util.List;
import java.util.Set;

@Mapper
public interface CommunityPostImageMapper extends BaseMapper<CommunityPostImage> {

    @Select("""
            SELECT id FROM community_post_image
            WHERE id = #{id} AND status = 'UPLOADING' AND expire_time > CURRENT_TIMESTAMP
            FOR UPDATE
            """)
    Long lockUploading(long id);

    @Update("""
            UPDATE community_post_image
            SET status = 'PENDING', expire_time = CURRENT_TIMESTAMP + INTERVAL 24 HOUR
            WHERE id = #{id} AND status = 'UPLOADING' AND expire_time > CURRENT_TIMESTAMP
            """)
    int markPending(long id);

    @Select("""
            <script>
            SELECT id, status FROM community_post_image
            WHERE owner_id = #{ownerId}
              AND ((status = 'ATTACHED' AND post_id = #{postId})
                   OR (status = 'PENDING' AND expire_time &gt; CURRENT_TIMESTAMP))
              AND id IN
              <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY id
            FOR UPDATE
            </script>
            """)
    List<CommunityPostImage> lockAttachable(@Param("ownerId") long ownerId, @Param("postId") long postId,
                                           @Param("ids") Set<Long> ids);

    @Update("""
            <script>
            UPDATE community_post_image
            SET post_id = #{postId}, status = 'ATTACHED', expire_time = NULL
            WHERE status = 'PENDING' AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    int attachPending(@Param("postId") long postId, @Param("ids") List<Long> ids);

    @Update("""
            <script>
            UPDATE community_post_image
            SET status = 'RETIRED', expire_time = CURRENT_TIMESTAMP + INTERVAL 24 HOUR
            WHERE post_id = #{postId} AND status = 'ATTACHED'
            <if test="!retainedIds.isEmpty()">
                AND id NOT IN
                <foreach collection="retainedIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </if>
            </script>
            """)
    int retireOmitted(@Param("postId") long postId, @Param("retainedIds") Set<Long> retainedIds);

    @Select("""
            SELECT i.id, i.object_key, i.media_type, i.size_bytes
            FROM community_post_image i
            LEFT JOIN community_post p ON p.id = i.post_id AND p.is_delete = 0
            WHERE i.id = #{id}
              AND ((i.status = 'ATTACHED' AND p.id IS NOT NULL)
                   OR (i.status = 'PENDING' AND i.owner_id = #{viewerId}
                       AND i.expire_time > CURRENT_TIMESTAMP))
            """)
    CommunityPostImage selectReadable(@Param("id") long id, @Param("viewerId") long viewerId);

    @Select("""
            SELECT id, object_key FROM community_post_image
            WHERE status IN ('UPLOADING', 'PENDING', 'RETIRED', 'DELETING')
              AND expire_time <= CURRENT_TIMESTAMP
            ORDER BY expire_time, id
            LIMIT 100
            """)
    List<CommunityPostImage> selectExpired();

    @Update("""
            UPDATE community_post_image
            SET status = 'DELETING', expire_time = CURRENT_TIMESTAMP + INTERVAL 10 MINUTE
            WHERE id = #{id}
              AND status IN ('UPLOADING', 'PENDING', 'RETIRED', 'DELETING')
              AND expire_time <= CURRENT_TIMESTAMP
            """)
    int claimDeletion(long id);
}
