package org.example.knowledgehub.model.vo.community;

import lombok.Getter;
import org.example.knowledgehub.model.vo.classroom.PageVO;

import java.util.List;

@Getter
public class CommunityCommentPageVO extends PageVO<CommunityCommentVO> {
    private final CommunityTopCommentVO topComment;

    public CommunityCommentPageVO(List<CommunityCommentVO> records, long total, long size,
                                  long current, long pages, CommunityTopCommentVO topComment) {
        super(records, total, size, current, pages);
        this.topComment = topComment;
    }
}
