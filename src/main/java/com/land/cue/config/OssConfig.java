package com.land.cue.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 创建 OSS 客户端，供文件上传业务使用。
 */
@Configuration
public class OssConfig {

    /**
     * 创建并交由 Spring 管理 OSS 客户端。
     * 应用关闭时调用 shutdown，释放客户端连接资源。
     */
    @Bean(destroyMethod = "shutdown")
    public OSS ossClient(OssProperties properties) {
        return new OSSClientBuilder().build(
                properties.getEndpoint(),
                properties.getAccessKeyId(),
                properties.getAccessKeySecret()
        );
    }
}