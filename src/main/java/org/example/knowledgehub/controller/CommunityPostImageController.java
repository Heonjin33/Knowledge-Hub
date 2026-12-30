package org.example.knowledgehub.controller;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.common.BaseResponse;
import org.example.knowledgehub.common.ResultUtils;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.model.vo.community.CommunityPostImageUploadVO;
import org.example.knowledgehub.service.UserService;
import org.example.knowledgehub.service.impl.CommunityPostImageService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RestController
public class CommunityPostImageController {

    @Resource
    private UserService userService;

    @Resource
    private CommunityPostImageService imageService;

    @PostMapping("/file/upload/community-image")
    public BaseResponse<CommunityPostImageUploadVO> upload(@RequestParam(name = "file", required = false) MultipartFile file,
                                                           HttpServletRequest request) {
        long ownerId = userService.getLoginUser(request).getId();
        return ResultUtils.success(imageService.upload(ownerId, file));
    }

    @GetMapping("/media/community/{imageId}")
    public ResponseEntity<byte[]> read(@PathVariable String imageId, HttpServletRequest request) {
        long id;
        try {
            if (!imageId.matches("[0-9]+") || (id = Long.parseLong(imageId)) < 1) {
                return error(HttpStatus.BAD_REQUEST);
            }
        } catch (NumberFormatException e) {
            return error(HttpStatus.BAD_REQUEST);
        }

        try {
            long viewerId = userService.getLoginUser(request).getId();
            var image = imageService.read(id, viewerId);
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.mediaType()))
                    .cacheControl(CacheControl.noStore().cachePrivate())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(image.bytes());
        } catch (BusinessException e) {
            if (e.getCode() == ErrorCode.NOT_LOGIN_ERROR.getCode()) {
                return error(HttpStatus.UNAUTHORIZED);
            }
            if (e.getCode() == ErrorCode.NOT_FOUND_ERROR.getCode()) {
                return error(HttpStatus.NOT_FOUND);
            }
            return error(HttpStatus.INTERNAL_SERVER_ERROR);
        } catch (RuntimeException e) {
            log.warn("文章图片读取失败，图片 ID={}", id, e);
            return error(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private ResponseEntity<byte[]> error(HttpStatus status) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore().cachePrivate()).build();
    }
}
