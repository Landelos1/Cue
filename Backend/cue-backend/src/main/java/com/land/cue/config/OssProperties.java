package com.land.cue.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * OSS 配置属性。
 * 将 application.yml 中 cue.oss 下的配置绑定到这些字段。
 */
@Data
@Component
@ConfigurationProperties(prefix = "cue.oss")
public class OssProperties {

    // OSS 服务地址
    private String endpoint;

    // 存储空间名称
    private String bucketName;

    // 访问密钥 ID
    private String accessKeyId;

    // 访问密钥 Secret
    private String accessKeySecret;
}