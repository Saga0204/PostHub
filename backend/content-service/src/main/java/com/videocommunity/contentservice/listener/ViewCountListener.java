package com.videocommunity.contentservice.listener;

import com.rabbitmq.client.Channel;
import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.constant.RedisConstants;
import com.videocommunity.contentservice.entity.Post;
import com.videocommunity.contentservice.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class ViewCountListener {

    private final PostMapper postMapper;
    private final StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = MqConstants.QUEUE_PLAY_COUNT, concurrency = "3-5")
    public void handleViewCount(Long postId, Channel channel,
                                @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            stringRedisTemplate.opsForValue().increment(
                    RedisConstants.KEY_VIDEO_PLAY_COUNT + postId);
            // Update hot ranking ZSet
            stringRedisTemplate.opsForZSet().incrementScore("post:hot",
                    String.valueOf(postId), 1);

            Post post = postMapper.selectById(postId);
            if (post != null) {
                post.setViewCount(post.getViewCount() + 1);
                postMapper.updateById(post);
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("浏览量统计消费失败: postId={}", postId, e);
            try {
                channel.basicNack(deliveryTag, false, true);
            } catch (IOException ex) {
                log.error("消息拒绝失败", ex);
            }
        }
    }
}
