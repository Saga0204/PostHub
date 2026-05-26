package com.videocommunity.contentservice.listener;

import com.rabbitmq.client.Channel;
import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.contentservice.entity.Bookmark;
import com.videocommunity.contentservice.entity.ReadHistory;
import com.videocommunity.contentservice.mapper.BookmarkMapper;
import com.videocommunity.contentservice.mapper.ReadHistoryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * 书签和阅读历史的MQ异步持久化消费者
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContentPersistenceListener {

    private final BookmarkMapper bookmarkMapper;
    private final ReadHistoryMapper readHistoryMapper;
    private final SnowflakeIdGenerator snowflakeIdGenerator;

    @RabbitListener(queues = MqConstants.QUEUE_BOOKMARK, concurrency = "2-3")
    public void handleBookmark(String msg, Channel channel,
                               @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            String[] parts = msg.split(":");
            Long userId = Long.valueOf(parts[0]);
            Long postId = Long.valueOf(parts[1]);
            int action = Integer.parseInt(parts[2]); // 1=add, 0=remove

            if (action == 1) {
                if (!bookmarkMapper.exists(userId, postId)) {
                    Bookmark b = new Bookmark();
                    b.setId(snowflakeIdGenerator.nextId());
                    b.setUserId(userId);
                    b.setPostId(postId);
                    b.setCreateTime(LocalDateTime.now());
                    bookmarkMapper.insert(b);
                }
            } else {
                bookmarkMapper.delete(userId, postId);
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("书签持久化消费失败: msg={}", msg, e);
            handleNack(channel, deliveryTag);
        }
    }

    @RabbitListener(queues = MqConstants.QUEUE_READ_HISTORY, concurrency = "2-3")
    public void handleReadHistory(String msg, Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            String[] parts = msg.split(":");
            Long userId = Long.valueOf(parts[0]);
            Long postId = Long.valueOf(parts[1]);
            Long readPosition = parts.length > 2 ? Long.valueOf(parts[2]) : 0L;

            ReadHistory existing = readHistoryMapper.selectByUserAndPost(userId, postId);
            LocalDateTime now = LocalDateTime.now();
            if (existing != null) {
                existing.setReadPosition(readPosition);
                existing.setUpdateTime(now);
                readHistoryMapper.update(existing);
            } else {
                ReadHistory h = new ReadHistory();
                h.setId(snowflakeIdGenerator.nextId());
                h.setUserId(userId);
                h.setPostId(postId);
                h.setReadPosition(readPosition);
                h.setCreateTime(now);
                h.setUpdateTime(now);
                readHistoryMapper.insert(h);
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("阅读历史持久化消费失败: msg={}", msg, e);
            handleNack(channel, deliveryTag);
        }
    }

    private void handleNack(Channel channel, long deliveryTag) {
        try {
            channel.basicNack(deliveryTag, false, true);
        } catch (IOException ex) {
            log.error("消息拒绝失败", ex);
        }
    }
}
