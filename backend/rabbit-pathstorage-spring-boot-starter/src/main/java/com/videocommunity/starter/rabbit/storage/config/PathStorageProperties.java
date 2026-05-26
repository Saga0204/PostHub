package com.videocommunity.starter.rabbit.storage.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashSet;
import java.util.Set;

@Data
@ConfigurationProperties(prefix = "path.storage")
public class PathStorageProperties {

    private Set<String> pathSet = new HashSet<>();

    private String queueName;

    private String pathLog;
}
