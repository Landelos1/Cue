package com.land.cue.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 缓存重建线程池。
 * 将数据库查询和缓存更新交给后台线程执行。
 */
@Configuration
public class CacheExecutorConfig {

    @Bean("cacheRebuildExecutor")
    public ThreadPoolTaskExecutor cacheRebuildExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(2); // 核心线程数
        executor.setMaxPoolSize(4); // 最多同时执行 4 个任务
        executor.setQueueCapacity(0); // 不积压重建任务
        executor.setThreadNamePrefix("cache-rebuild-");

        // 线程池繁忙时拒绝任务，由调用处捕获处理
        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.AbortPolicy()
        );

        return executor;
    }
}