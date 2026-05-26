package com.videocommunity.starter.rabbit.storage.config;

import cn.hutool.core.io.FileUtil;
import cn.hutool.json.JSONUtil;
import com.videocommunity.starter.rabbit.storage.consumer.PathConsumer;
import com.videocommunity.starter.rabbit.storage.core.PathStorage;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

@Configuration
@EnableConfigurationProperties(PathStorageProperties.class)
@ConditionalOnClass(ConnectionFactory.class)
@ConditionalOnSingleCandidate(ConnectionFactory.class)
@AutoConfigureAfter(RabbitAutoConfiguration.class)
public class PathStorageAutoConfig implements InitializingBean {

    @Autowired
    private PathStorageProperties pathStorageProperties;

    @Bean
    public Set<String> pathSet() {
        return pathStorageProperties.getPathSet();
    }

    @Bean
    public PathConsumer pathConsumer() {
        PathConsumer pathConsumer = new PathConsumer();
        pathConsumer.setPathStorageProperties(this.pathStorageProperties);
        return pathConsumer;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        String pathLog = pathStorageProperties.getPathLog();

        String jsonStr = FileUtil.readString(pathLog, StandardCharsets.UTF_8);
        PathStorage pathStorage = JSONUtil.toBean(jsonStr, PathStorage.class);
        if (pathStorage == null) {
            pathStorage = new PathStorage();
        }

        if (pathStorage.getPathSet() == null) {
            pathStorage.setPathSet(new HashSet<>());
        }

        pathStorageProperties.setPathSet(pathStorage.getPathSet());
    }

}
