package org.example.knowledgehub.model.vo.classspace;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 班级共享文件响应对象。
 * 面向前端返回文件展示信息、上传人信息以及下载地址。
 */
@Data
public class ClassSharedFileVO implements Serializable {

    /**
     * 共享文件 ID。
     */
    private Long id;

    /**
     * 班级 ID。
     */
    private Long classId;

    /**
     * 上传教师 ID。
     */
    private Long uploaderId;

    /**
     * 上传教师展示名。
     */
    private String uploaderName;

    /**
     * 上传教师头像。
     */
    private String uploaderAvatar;

    /**
     * 原始文件名。
     */
    private String originalName;

    /**
     * 文件 MIME 类型。
     */
    private String contentType;

    /**
     * 文件大小，单位字节。
     */
    private Long fileSize;

    /**
     * 文件备注说明。
     */
    private String description;

    /**
     * 下载接口地址。
     */
    private String downloadUrl;

    /**
     * 预览接口地址。
     */
    private String previewUrl;

    /**
     * 上传时间。
     */
    private LocalDateTime createTime;

    private static final long serialVersionUID = 1L;
}
