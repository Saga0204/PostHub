package com.videocommunity.userservice.listener;

import com.rabbitmq.client.Channel;
import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.userservice.entity.Follow;
import com.videocommunity.userservice.mapper.FollowMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class FollowPersistenceListener {

    private final FollowMapper followMapper;
    private final SnowflakeIdGenerator snowflakeIdGenerator;

    @RabbitListener(queues = MqConstants.QUEUE_FOLLOW, concurrency = "3-5")
    public void handleFollow(String msg, Channel channel,
                              @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            String[] parts = msg.split(":");
            Long userId = Long.valueOf(parts[0]);
            Long followUserId = Long.valueOf(parts[1]);
            int status = Integer.parseInt(parts[2]);

            if (status == 1) {
                Follow follow = new Follow();
                follow.setId(snowflakeIdGenerator.nextId());
                follow.setUserId(userId);
                follow.setFollowUserId(followUserId);
                follow.setCreateTime(LocalDateTime.now());
                followMapper.insert(follow);
            } else {
                followMapper.deleteByUserIdAndFollowUserId(userId, followUserId);
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("关注MQ消费失败: msg={}", msg, e);
            try {
                channel.basicNack(deliveryTag, false, true);
            } catch (IOException ex) {
                log.error("消息拒绝失败", ex);
            }
        }
    }
}
