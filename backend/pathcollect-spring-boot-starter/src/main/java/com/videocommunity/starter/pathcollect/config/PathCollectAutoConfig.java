package com.videocommunity.starter.pathcollect.config;


import com.videocommunity.starter.pathcollect.core.PathCollect;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

@Configuration
@EnableConfigurationProperties(PathCollectProperties.class)
public class PathCollectAutoConfig {

    @Bean
    @Scope("singleton")
    public PathCollect pathCollect(PathCollectProperties properties) {
        return new PathCollect(properties);
    }

}
