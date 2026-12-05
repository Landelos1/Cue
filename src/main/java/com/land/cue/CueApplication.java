package com.land.cue;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.land.cue.mapper") // 统一扫描 Mapper 接口
public class CueApplication {

    public static void main(String[] args) {
        SpringApplication.run(CueApplication.class, args);
    }
}
