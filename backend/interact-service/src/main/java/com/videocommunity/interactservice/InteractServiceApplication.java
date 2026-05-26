package com.videocommunity.interactservice;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.EnableEurekaClient;

@EnableEurekaClient
@SpringBootApplication(scanBasePackages = {"com.videocommunity"})
@MapperScan("com.videocommunity.interactservice.mapper")
public class InteractServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(InteractServiceApplication.class, args);
    }
}
