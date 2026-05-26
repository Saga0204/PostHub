package com.videocommunity.pathcollect.rabbit;

import com.videocommunity.starter.pathcollect.core.PathCollect;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Configuration
public class RabbitPathCollectAutoConfig {

    @Value("${spring.application.name:unknown}")
    private String applicationName;

    @Value("${path.collect.queue-name:controller.path.collect}")
    private String queueName;

    private final PathCollect pathCollect;
    private final RabbitTemplate rabbitTemplate;

    public RabbitPathCollectAutoConfig(PathCollect pathCollect, RabbitTemplate rabbitTemplate) {
        this.pathCollect = pathCollect;
        this.rabbitTemplate = rabbitTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void sendPathsToGateway() {
        List<String> loginCheckPaths = pathCollect.getLoginCheckPath();
        Set<String> pathPrefixSet = loginCheckPaths.stream()
                .map(path -> {
                    int colonIndex = path.lastIndexOf(":");
                    String purePath = colonIndex > 0 ? path.substring(0, colonIndex) : path;
                    return purePath.replaceAll("\\{[^}]+\\}", "*");
                })
                .collect(Collectors.toSet());

        try {
            for (String path : pathPrefixSet) {
                rabbitTemplate.convertAndSend(queueName, path);
            }
            log.info("[{}] Sent {} login-check paths to queue '{}'",
                    applicationName, pathPrefixSet.size(), queueName);
        } catch (Exception e) {
            log.error("[{}] RabbitMQ 不可用，鉴权路径发送失败，共{}条路径。请检查 RabbitMQ 是否已启动。",
                    applicationName, pathPrefixSet.size(), e);
        }
    }
}
