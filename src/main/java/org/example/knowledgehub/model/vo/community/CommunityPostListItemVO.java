package org.example.knowledgehub.model.vo.community;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommunityPostListItemVO extends CommunityPostVO {
    private CommunityTopCommentVO topComment;
}
