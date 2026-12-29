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
import org.example.knowledgehub.model.entity.User;
import org.example.knowledgehub.model.vo.classroom.PageVO;
import org.example.knowledgehub.model.vo.community.CommunityPostVO;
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
    public BaseResponse<PageVO<CommunityPostVO>> listPosts(
            @RequestParam(name = "scope", defaultValue = "all") String scope,
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        ThrowUtils.throwIf(
                !"all".equals(scope) && !"mine".equals(scope),
                ErrorCode.PARAMS_ERROR, "scope 只能是 all 或 mine"
        );
        ThrowUtils.throwIf(pageNum < 1, ErrorCode.PARAMS_ERROR, "pageNum 必须大于等于 1");
        ThrowUtils.throwIf(pageSize < 1 || pageSize > 50, ErrorCode.PARAMS_ERROR, "pageSize 必须在 1 到 50 之间");

        PageVO<CommunityPostVO> result = communityPostService.listPosts(loginUser, scope, pageNum, pageSize);
        return ResultUtils.success(result);
    }

    /**
     * 查询一条未删除的帖子，并返回当前账号可执行的操作。
     */
    @GetMapping("/posts/{postId}")
    public BaseResponse<CommunityPostVO> getPost(@PathVariable("postId") String postId,
                                                HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.getPost(loginUser, parsePostId(postId)));
    }

    /**
     * 以当前账号为作者发布帖子，返回新帖的详情。
     */
    @PostMapping("/posts")
    public BaseResponse<CommunityPostVO> createPost(@RequestBody CommunityPostWriteRequest body,
                                                   HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.createPost(loginUser, readTextContent(body)));
    }

    /**
     * 将作者自己的帖子替换为请求中的完整正文。
     */
    @PutMapping("/posts/{postId}")
    public BaseResponse<CommunityPostVO> updatePost(@PathVariable("postId") String postId,
                                                   @RequestBody CommunityPostWriteRequest body,
                                                   HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.updatePost(loginUser, parsePostId(postId),
                readTextContent(body)));
    }

    /**
     * 删除作者自己的帖子，或由教师删除任意帖子。
     */
    @DeleteMapping("/posts/{postId}")
    public BaseResponse<Boolean> deletePost(@PathVariable("postId") String postId,
                                            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(communityPostService.deletePost(loginUser, parsePostId(postId)));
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

    /**
     * 将十进制路径参数转换为数据库使用的正整数 ID。
     */
    private long parsePostId(String postId) {
        String message = "postId 必须是有效的正整数";
        ThrowUtils.throwIf(!postId.matches("[0-9]+"), ErrorCode.PARAMS_ERROR, message);
        try {
            long id = Long.parseLong(postId);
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
}
