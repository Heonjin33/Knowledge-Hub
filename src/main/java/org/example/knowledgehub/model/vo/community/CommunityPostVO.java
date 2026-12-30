package org.example.knowledgehub.model.vo.community;

import lombok.Data;
import org.example.knowledgehub.model.entity.CommunityPostFormat;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 动态广场共用的帖子响应，操作权限和点赞状态随当前登录账号变化。
 */
@Data
public class CommunityPostVO implements Serializable {

    /** 帖子 ID，以字符串返回以保留雪花 ID 的精度。 */
    private String id;

    /** 作者账号 ID，以字符串返回。 */
    private String authorId;

    /** 作者昵称，用户资料不可用时为空。 */
    private String authorNickname;

    /** 作者头像地址，用户资料或头像不可用时为空。 */
    private String authorAvatar;

    private CommunityPostFormat contentFormat;

    private String title;

    private String summary;

    /** 首次发布时间，也是列表排序使用的时间。 */
    private LocalDateTime createTime;

    /** 最近一次更新时间。 */
    private LocalDateTime updateTime;

    /** 当前账号是作者时可以编辑。 */
    private boolean canEdit;

    /** 当前账号是作者或平台教师时可以删除。 */
    private boolean canDelete;

    /** 帖子评论数 */
    private long commentCount;

    /** 点赞数  */
    private long likeCount;

    /** 阅览数 */
    private long viewCount;

    /** 当前用户是否点赞 */
    private boolean likedByMe;
}
