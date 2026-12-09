package com.land.cue;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling // 开启订单超时扫描等定时任务
@MapperScan("com.land.cue.mapper") // 统一扫描 Mapper 接口
public class CueApplication {

    public static void main(String[] args) {
        SpringApplication.run(CueApplication.class, args);
    }
}
