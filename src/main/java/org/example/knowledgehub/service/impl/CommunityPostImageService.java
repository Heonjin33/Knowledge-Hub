package org.example.knowledgehub.service.impl;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.exception.CosServiceException;
import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.CannedAccessControlList;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.config.CosConfig;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.mapper.community.CommunityPostImageMapper;
import org.example.knowledgehub.model.entity.CommunityPostImage;
import org.example.knowledgehub.model.vo.community.CommunityPostImageUploadVO;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@Slf4j
public class CommunityPostImageService {

    private static final int MAX_FILE_SIZE = 5 * 1024 * 1024;
    private static final int DECODER_PREVIEW_EDGE = 512;

    @Resource
    private CommunityPostImageMapper imageMapper;

    @Resource
    private COSClient cosClient;

    @Resource
    private CosConfig cosConfig;

    @Resource
    private PlatformTransactionManager transactionManager;

    public CommunityPostImageUploadVO upload(long ownerId, MultipartFile file) {
        ThrowUtils.throwIf(file == null || file.isEmpty(), ErrorCode.PARAMS_ERROR, "上传文件不能为空");
        ThrowUtils.throwIf(file.getSize() > MAX_FILE_SIZE, ErrorCode.FILE_SIZE_EXCEED, "图片最大为 5 MiB");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_ERROR, "读取上传文件失败");
        }
        ThrowUtils.throwIf(bytes.length > MAX_FILE_SIZE, ErrorCode.FILE_SIZE_EXCEED, "图片最大为 5 MiB");
        ImageFormat format = detectFormat(bytes);
        String bucket = cosConfig.getBucket();
        ThrowUtils.throwIf(!StringUtils.hasText(bucket), ErrorCode.FILE_UPLOAD_ERROR, "COS 存储尚未配置");

        var image = new CommunityPostImage();
        image.setOwnerId(ownerId);
        image.setObjectKey("community/images/" + ownerId + "/" + UUID.randomUUID() + "." + format.extension);
        image.setMediaType(format.mediaType);
        image.setSizeBytes((long) bytes.length);
        image.setStatus(CommunityPostImage.Status.UPLOADING);
        image.setExpireTime(LocalDateTime.now().plusHours(24));

        try {
            ThrowUtils.throwIf(imageMapper.insert(image) != 1, ErrorCode.FILE_UPLOAD_ERROR, "登记图片上传失败");
            return new TransactionTemplate(transactionManager).execute(transaction -> {
                // 清理任务与 COS 写入竞争同一张图片的行锁。
                ThrowUtils.throwIf(imageMapper.lockUploading(image.getId()) == null, ErrorCode.FILE_UPLOAD_ERROR,
                        "上传登记已过期");
                var metadata = new ObjectMetadata();
                metadata.setContentType(format.mediaType);
                metadata.setContentLength(bytes.length);
                cosClient.putObject(new PutObjectRequest(bucket, image.getObjectKey(),
                        new ByteArrayInputStream(bytes), metadata).withCannedAcl(CannedAccessControlList.Private));
                ThrowUtils.throwIf(imageMapper.markPending(image.getId()) != 1,
                        ErrorCode.FILE_UPLOAD_ERROR, "保存图片记录失败");
                CommunityPostImage saved = imageMapper.selectById(image.getId());
                return new CommunityPostImageUploadVO(saved.getId().toString(),
                        CommunityPostContent.IMAGE_URL_PREFIX + saved.getId(), saved.getExpireTime());
            });
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            // 保留已登记的记录，供清理任务回收可能写入成功的 COS 对象。
            log.warn("文章图片上传失败，图片 ID={}", image.getId(), e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_ERROR);
        }
    }

    public ReadableImage read(long imageId, long viewerId) {
        CommunityPostImage image = imageMapper.selectReadable(imageId, viewerId);
        ThrowUtils.throwIf(image == null, ErrorCode.NOT_FOUND_ERROR);
        String bucket = cosConfig.getBucket();
        ThrowUtils.throwIf(!StringUtils.hasText(bucket), ErrorCode.SYSTEM_ERROR, "COS 存储尚未配置");
        try (COSObject object = cosClient.getObject(bucket, image.getObjectKey())) {
            int expectedSize = Math.toIntExact(image.getSizeBytes());
            ThrowUtils.throwIf(expectedSize <= 0 || expectedSize > MAX_FILE_SIZE, ErrorCode.SYSTEM_ERROR);
            byte[] bytes = object.getObjectContent().readNBytes(expectedSize + 1);
            ThrowUtils.throwIf(bytes.length != expectedSize, ErrorCode.SYSTEM_ERROR, "图片长度不匹配");
            return new ReadableImage(image.getMediaType(), bytes);
        } catch (IOException e) {
            log.warn("文章图片读取失败，图片 ID={}", imageId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR);
        }
    }

    @Scheduled(fixedDelayString = "${community.image.cleanup-delay-ms:60000}")
    public void cleanExpired() {
        String bucket = cosConfig.getBucket();
        if (!StringUtils.hasText(bucket)) {
            return;
        }
        for (CommunityPostImage image : imageMapper.selectExpired()) {
            try {
                if (imageMapper.claimDeletion(image.getId()) == 1) {
                    deleteObject(bucket, image.getObjectKey());
                    imageMapper.deleteById(image.getId());
                }
            } catch (RuntimeException e) {
                log.warn("文章图片清理失败，将重试，图片 ID={}", image.getId(), e);
            }
        }
    }

    private void deleteObject(String bucket, String key) {
        try {
            cosClient.deleteObject(bucket, key);
        } catch (CosServiceException e) {
            if (!"NoSuchKey".equals(e.getErrorCode())) {
                throw e;
            }
        }
    }

    private ImageFormat detectFormat(byte[] bytes) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new BusinessException(ErrorCode.FILE_TYPE_NOT_ALLOWED);
            }
            ImageReader reader = readers.next();
            try {
                ImageFormat format = switch (reader.getFormatName().toUpperCase(Locale.ROOT)) {
                    case "JPEG", "JPG" -> ImageFormat.JPEG;
                    case "PNG" -> ImageFormat.PNG;
                    case "WEBP" -> ImageFormat.WEBP;
                    default -> throw new BusinessException(ErrorCode.FILE_TYPE_NOT_ALLOWED);
                };
                reader.setInput(input, true, true);
                var decodeWarning = new AtomicBoolean();
                reader.addIIOReadWarningListener((source, message) -> decodeWarning.set(true));
                int edge = Math.max(reader.getWidth(0), reader.getHeight(0));
                int step = Math.max(1, (edge - 1) / DECODER_PREVIEW_EDGE + 1);
                var parameters = reader.getDefaultReadParam();
                parameters.setSourceSubsampling(step, step, 0, 0);
                // 解码验证图片内容。缩采样仅用于验证，上传保留原图字节。
                reader.read(0, parameters);
                ThrowUtils.throwIf(decodeWarning.get(), ErrorCode.FILE_TYPE_NOT_ALLOWED, "图片内容无法正常解码");
                return format;
            } finally {
                reader.dispose();
            }
        } catch (BusinessException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new BusinessException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "图片内容无法正常解码");
        }
    }

    public record ReadableImage(String mediaType, byte[] bytes) {
    }

    private enum ImageFormat {
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png"),
        WEBP("webp", "image/webp");

        private final String extension;
        private final String mediaType;

        ImageFormat(String extension, String mediaType) {
            this.extension = extension;
            this.mediaType = mediaType;
        }
    }
}
