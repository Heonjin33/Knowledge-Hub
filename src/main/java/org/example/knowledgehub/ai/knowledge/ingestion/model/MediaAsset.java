package org.example.knowledgehub.ai.knowledge.ingestion.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 单个媒体资源（图片、音频、视频等）的元数据模型。
 *
 * <p>记录 assetId、媒体类型、替代文本描述和二进制数据，
 * 目前版本仅存储元信息，实际二进制文件可挂载至对象存储。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MediaAsset {

    private String assetId;
    private String type;
    private String altText;
    private byte[] data;
    private String fileName;
    private Map<String, Object> attributes;
}
