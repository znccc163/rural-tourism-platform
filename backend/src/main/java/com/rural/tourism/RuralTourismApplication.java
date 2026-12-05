package com.rural.tourism;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.rural.tourism.mapper")
@EnableScheduling
public class RuralTourismApplication {

    public static void main(String[] args) {
        SpringApplication.run(RuralTourismApplication.class, args);
    }
}
