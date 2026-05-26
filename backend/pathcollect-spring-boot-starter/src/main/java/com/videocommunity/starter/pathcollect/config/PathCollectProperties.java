package com.videocommunity.starter.pathcollect.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "path.collect")
public class PathCollectProperties {

    private String controllerPath;

}
