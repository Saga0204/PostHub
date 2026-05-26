package com.videocommunity.starter.rabbit.storage.consumer;

import cn.hutool.core.io.FileUtil;
import cn.hutool.json.JSONUtil;
import com.videocommunity.starter.rabbit.storage.config.PathStorageProperties;
import com.videocommunity.starter.rabbit.storage.core.PathStorage;
import lombok.Data;
import org.springframework.amqp.rabbit.annotation.RabbitListener;

import java.nio.charset.StandardCharsets;

@Data
public class PathConsumer {

    private PathStorageProperties pathStorageProperties;

    @RabbitListener(queues = "${path.storage.queue-name}")
    public void pathListener(String message) {
        pathStorageProperties.getPathSet().add(message);
        // 每次收到新路径立即落盘，不怕进程崩溃
        PathStorage ps = new PathStorage();
        ps.setPathSet(pathStorageProperties.getPathSet());
        FileUtil.writeString(JSONUtil.toJsonStr(ps),
                pathStorageProperties.getPathLog(), StandardCharsets.UTF_8);
    }
}
