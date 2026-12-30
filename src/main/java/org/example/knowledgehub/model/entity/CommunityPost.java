package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 动态广场帖子，对应 {@code community_post} 表，包含内部删除审计字段。
 */
@Data
@TableName("community_post")
public class CommunityPost {

    /** 帖子 ID，在插入时由雪花算法生成。 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 作者账号 ID，对应用户表主键。 */
    private Long authorId;

    /** 纯文本或 Markdown 源文。 */
    private String content;

    private CommunityPostFormat contentFormat;

    private String title;

    private String summary;

    /** 逻辑删除标记，0 为正常，1 为已删除。 */
    @TableLogic(value = "0", delval = "1")
    private Integer isDelete;

    /** 首次删除该帖的操作者账号 ID，正常帖子为空。 */
    private Long deletedBy;

    /** 首次删除时间，正常帖子为空。 */
    private LocalDateTime deleteTime;

    /** 首次发布时间，由数据库在插入时生成。 */
    private LocalDateTime createTime;

    /** 最近更新时间，由数据库在记录变更时更新。 */
    private LocalDateTime updateTime;

    /** 当前可见的评论总数。 */
    private Long commentCount;

    /** 当前有效的点赞总数。 */
    private Long likeCount;

    /** 累计有效阅览量。 */
    private Long viewCount;
}
