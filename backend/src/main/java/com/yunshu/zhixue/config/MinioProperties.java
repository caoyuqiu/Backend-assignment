package com.yunshu.zhixue.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MinIO 配置项（对应 .env 中的 MinIO 相关变量）。
 */
@Data
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    /** API 地址，例如 http://127.0.0.1:9000 */
    private String endpoint;
    private String accessKey;
    private String secretKey;
    /** 录音桶 */
    private String recordingsBucket;
    /** 导出文件桶 */
    private String exportsBucket;
}
