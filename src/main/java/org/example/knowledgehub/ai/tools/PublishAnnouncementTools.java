package org.example.knowledgehub.ai.tools;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.model.dto.classspace.AnnouncementCreateRequest;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classspace.ClassAnnouncementVO;
import org.example.knowledgehub.service.ClassSpaceService;
import org.example.knowledgehub.service.UserService;

/**
 * 发布公告工具
 * <p>
 * 当老师对 AI 助手说"帮我发布一个公告，xxx"时，AI Agent 调用此工具完成公告发布。
 * 仅教师和助教可发布公告，普通学生无权限。
 */
@Slf4j
public class PublishAnnouncementTools {

    @Resource
    private ClassSpaceService classSpaceService;

    @Resource
    private UserService userService;

    /**
     * 发布班级公告。
     *
     * @param userId  当前操作用户 ID（从会话内存中获取）
     * @param classId 班级 ID
     * @param title   公告标题
     * @param content 公告内容
     * @param pinned  是否置顶：0-否，1-是（可选，默认 0）
     * @return 发布成功后的公告信息，包含公告 ID、标题、内容、发布时间等
     */
    @Tool("发布班级公告")
    public ClassAnnouncementVO publishAnnouncement(
            @ToolMemoryId Long userId,
            @ToolMemoryId Long classId,
            @P("公告标题，不能为空，最多100字符") String title,
            @P("公告正文内容，不能为空，最多5000字符") String content,
            @P(value = "是否置顶：0-否，1-是") Integer pinned) {

        log.info("[AI工具] 用户 {} 请求在班级 {} 发布公告，标题：{}", userId, classId, title);

        User loginUser = userService.getById(userId);
        if (loginUser == null) {
            throw new RuntimeException("用户不存在或未登录");
        }

        AnnouncementCreateRequest request = new AnnouncementCreateRequest();
        request.setClassId(classId);
        request.setTitle(title);
        request.setContent(content);
        request.setPinned(pinned == null ? 0 : pinned);

        ClassAnnouncementVO result = classSpaceService.createAnnouncement(request, loginUser);

        log.info("[AI工具] 用户 {} 成功在班级 {} 发布公告，公告ID：{}", userId, classId, result.getId());
        return result;
    }
}
