package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 帖子下的一级评论，包含供内部追踪的软删除审计字段。 */
@Data
@TableName("community_post_comment")
public class CommunityPostComment {

    /** 评论 ID，由应用生成雪花 ID。 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long postId;
    private Long authorId;
    private String content;

    /** 软删除标记，0 表示可见，1 表示已删除。 */
    @TableLogic(value = "0", delval = "1")
    private Integer isDelete;

    /** 首次删除评论的操作者账号 ID。 */
    private Long deletedBy;

    /** 数据库记录的首次删除时间。 */
    private LocalDateTime deleteTime;

    /** 数据库生成的评论发布时间。 */
    private LocalDateTime createTime;

    private Long likeCount;
}
