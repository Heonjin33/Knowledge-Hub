package org.example.knowledgehub.controller;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.dto.community.CommunityPostWriteRequest;
import org.example.knowledgehub.model.entity.CommunityPostFormat;
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentCreatedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentDeletedVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentLikeVO;
import org.example.knowledgehub.model.vo.community.CommunityCommentPageVO;
import org.example.knowledgehub.model.vo.community.CommunityPostDetailVO;
import org.example.knowledgehub.model.vo.community.CommunityPostLikeVO;
import org.example.knowledgehub.model.vo.community.CommunityPostListItemVO;
import org.example.knowledgehub.model.vo.community.CommunityPostViewVO;
import org.example.knowledgehub.service.CommunityPostService;
import org.example.knowledgehub.service.UserService;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 动态广场接口。所有操作都使用当前 Session 中的账号身份。
 */
@RestController
@RequestMapping("/community")
public class CommunityPostController {

    @Resource
    private UserService userService;

    @Resource
    private CommunityPostService communityPostService;

    /**
     * 分页查询全部动态或当前账号的动态。
     *
     * @param scope {@code all} 查询全站帖子，{@code mine} 查询当前账号发布的帖子
     * @param pageNum 页码，从 1 开始
     * @param pageSize 每页条数，范围为 1 到 50
     * @param request 用于读取登录状态的 HTTP 请求
     * @return 当前页的帖子和分页信息
     */
    @GetMapping("/posts")
    public BaseResponse<PageVO<CommunityPostListItemVO>> listPosts(
            @RequestParam(name = "scope", defaultValue = "all") String scope,
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        ThrowUtils.throwIf(
                !"all".equals(scope) && !"mine".equals(scope),
                ErrorCode.PARAMS_ERROR, "scope 只能是 all 或 mine"
        );
        validatePage(pageNum, pageSize);

        PageVO<CommunityPostListItemVO> result = communityPostService.listPosts(loginUser, scope, pageNum, pageSize);
        return ResultUtils.success(result);
    }

    /**
     * 读取可见帖子的内容、互动摘要和当前账号的操作权限。阅览量由上报接口更新。
     */
    @GetMapping("/posts/{postId}")
    public BaseResponse<CommunityPostDetailVO> getPost(@PathVariable("postId") String postId,
                                                HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.getPost(loginUser, parseId(postId, "postId")));
    }

    /**
     * 以当前账号为作者发布帖子，返回新帖的详情。
     */
    @PostMapping("/posts")
    public BaseResponse<CommunityPostDetailVO> createPost(@RequestBody CommunityPostWriteRequest body,
                                                   HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.createPost(loginUser, readTextContent(body),
                readContentFormat(body.contentFormat()), readTitle(body.title())));
    }

    /**
     * 将作者自己的帖子替换为请求中的完整正文。
     */
    @PutMapping("/posts/{postId}")
    public BaseResponse<CommunityPostDetailVO> updatePost(@PathVariable("postId") String postId,
                                                   @RequestBody CommunityPostWriteRequest body,
                                                   HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.updatePost(loginUser, parseId(postId, "postId"),
                readTextContent(body), readContentFormat(body.contentFormat()), readTitle(body.title())));
    }

    /**
     * 删除作者自己的帖子，或由教师删除任意帖子。
     */
    @DeleteMapping("/posts/{postId}")
    public BaseResponse<Boolean> deletePost(@PathVariable("postId") String postId,
                                            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.deletePost(loginUser, parseId(postId, "postId")));
    }

    /**
     * 分页查询指定帖子的可见评论。默认从第 1 页开始，每页 10 条。
     * 响应包含当前账号对每条评论的删除权限。
     */
    @GetMapping("/posts/{postId}/comments")
    public BaseResponse<CommunityCommentPageVO> listComments(
            @PathVariable("postId") String postId,
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "sort", defaultValue = "latest") String sort,
            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        validatePage(pageNum, pageSize);
        boolean hot = "hot".equals(sort);
        ThrowUtils.throwIf(!hot && !"latest".equals(sort), ErrorCode.PARAMS_ERROR, "sort 只能是 latest 或 hot");
        return ResultUtils.success(communityPostService.listComments(loginUser, parseId(postId, "postId"),
                pageNum, pageSize, hot));
    }

    /**
     * 使用 Session 中的账号发表评论。请求体提供纯文本正文，响应返回新评论和更新后的评论数。
     */
    @PostMapping("/posts/{postId}/comments")
    public BaseResponse<CommunityCommentCreatedVO> createComment(@PathVariable("postId") String postId,
                                                                  @RequestBody CommunityPostWriteRequest body,
                                                                  HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.createComment(loginUser, parseId(postId, "postId"),
                readTextContent(body)));
    }

    /**
     * 逻辑删除指定帖子下的一条评论并返回评论数。评论作者和平台教师可以操作。
     */
    @DeleteMapping("/posts/{postId}/comments/{commentId}")
    public BaseResponse<CommunityCommentDeletedVO> deleteComment(@PathVariable("postId") String postId,
                                                                  @PathVariable("commentId") String commentId,
                                                                  HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.deleteComment(loginUser, parseId(postId, "postId"),
                parseId(commentId, "commentId")));
    }

    @PutMapping("/posts/{postId}/comments/{commentId}/like")
    public BaseResponse<CommunityCommentLikeVO> likeComment(@PathVariable("postId") String postId,
                                                            @PathVariable("commentId") String commentId,
                                                            HttpServletRequest request) {
        return setCommentLiked(postId, commentId, request, true);
    }

    @DeleteMapping("/posts/{postId}/comments/{commentId}/like")
    public BaseResponse<CommunityCommentLikeVO> unlikeComment(@PathVariable("postId") String postId,
                                                              @PathVariable("commentId") String commentId,
                                                              HttpServletRequest request) {
        return setCommentLiked(postId, commentId, request, false);
    }

    private BaseResponse<CommunityCommentLikeVO> setCommentLiked(String postId, String commentId,
                                                                 HttpServletRequest request, boolean liked) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.setCommentLiked(loginUser, parseId(postId, "postId"),
                parseId(commentId, "commentId"), liked));
    }

    /**
     * 将当前账号的状态设为已点赞，重复请求也返回当前点赞状态和总数。
     */
    @PutMapping("/posts/{postId}/like")
    public BaseResponse<CommunityPostLikeVO> likePost(@PathVariable("postId") String postId,
                                                      HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.setLiked(loginUser, parseId(postId, "postId"), true));
    }

    /**
     * 将当前账号的状态设为未点赞，重复请求也返回当前点赞状态和总数。
     */
    @DeleteMapping("/posts/{postId}/like")
    public BaseResponse<CommunityPostLikeVO> unlikePost(@PathVariable("postId") String postId,
                                                        HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.setLiked(loginUser, parseId(postId, "postId"), false));
    }

    /**
     * 接收详情页的阅览上报。每次成功上报增加一次阅览并返回累计值。
     */
    @PostMapping("/posts/{postId}/views")
    public BaseResponse<CommunityPostViewVO> reportView(@PathVariable("postId") String postId,
                                                        HttpServletRequest request) {
        // 按请求次数计数，Session 用于确认账号有权阅览可见帖子。
        userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.reportView(parseId(postId, "postId")));
    }

    /**
     * 将分页数值等绑定失败统一返回为业务参数错误。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public BaseResponse<?> handleInvalidParameter(MethodArgumentTypeMismatchException e) {
        return ResultUtils.error(ErrorCode.PARAMS_ERROR, "参数格式错误：" + e.getName());
    }

    /**
     * 将无请求体或无法解析的 JSON 返回为业务参数错误。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public BaseResponse<?> handleInvalidBody() {
        return ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求体必须是有效的 JSON 对象");
    }

    /** 校验帖子和评论共用的分页范围。 */
    private void validatePage(int pageNum, int pageSize) {
        ThrowUtils.throwIf(pageNum < 1, ErrorCode.PARAMS_ERROR, "pageNum 必须大于等于 1");
        ThrowUtils.throwIf(pageSize < 1 || pageSize > 50, ErrorCode.PARAMS_ERROR, "pageSize 必须在 1 到 50 之间");
    }

    /** 将十进制路径参数转换为数据库使用的正整数 ID。 */
    private long parseId(String value, String name) {
        String message = name + " 必须是有效的正整数";
        ThrowUtils.throwIf(!value.matches("[0-9]+"), ErrorCode.PARAMS_ERROR, message);
        try {
            long id = Long.parseLong(value);
            ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR, message);
            return id;
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, message);
        }
    }

    /**
     * 校验 JSON 正文的类型，正文的长度和空白由业务层统一处理。
     */
    private String readTextContent(CommunityPostWriteRequest body) {
        JsonNode content = body.content();
        ThrowUtils.throwIf(content == null || !content.isTextual(), ErrorCode.PARAMS_ERROR,
                "content 必须是字符串");
        return content.textValue();
    }

    private CommunityPostFormat readContentFormat(JsonNode format) {
        if (format == null) {
            return null;
        }
        return switch (format.asText()) {
            case "PLAIN" -> CommunityPostFormat.PLAIN;
            case "MARKDOWN" -> CommunityPostFormat.MARKDOWN;
            default -> throw new BusinessException(ErrorCode.PARAMS_ERROR, "contentFormat 只能是 PLAIN 或 MARKDOWN");
        };
    }

    private String readTitle(JsonNode title) {
        if (title == null || title.isNull()) {
            return null;
        }
        ThrowUtils.throwIf(!title.isTextual(), ErrorCode.PARAMS_ERROR, "title 必须是字符串或 null");
        return title.textValue();
    }
}
