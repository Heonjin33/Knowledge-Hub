package org.example.knowledgehub.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("community_post_image")
public class CommunityPostImage {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long ownerId;
    private Long postId;
    private String objectKey;
    private String mediaType;
    private Long sizeBytes;
    private Status status;
    private LocalDateTime expireTime;

    public enum Status {
        UPLOADING, PENDING, ATTACHED, RETIRED, DELETING
    }
}
