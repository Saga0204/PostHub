package com.videocommunity.interactservice.listener;

import com.rabbitmq.client.Channel;
import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.interactservice.entity.*;
import com.videocommunity.interactservice.mapper.*;
import com.videocommunity.interactservice.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class InteractListener {

    private final LikeMapper likeMapper;
    private final CoinMapper coinMapper;
    private final FavoriteMapper favoriteMapper;
    private final PostStatMapper postStatMapper;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final NotificationService notificationService;

    @Transactional(rollbackFor = Exception.class)
    @RabbitListener(queues = MqConstants.QUEUE_LIKE, concurrency = "3-5")
    public void handleLike(String msg, Channel channel,
                           @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            String[] parts = msg.split(":");
            Long userId = Long.valueOf(parts[0]);
            Long videoId = Long.valueOf(parts[1]);
            int status = Integer.parseInt(parts[2]);

            Like like = new Like();
            like.setId(snowflakeIdGenerator.nextId());
            like.setUserId(userId);
            like.setVideoId(videoId);
            like.setStatus(status);
            like.setCreateTime(LocalDateTime.now());
            likeMapper.insert(like);

            if (status == 1) {
                postStatMapper.incrementLikeCount(videoId);
                createInteractNotification(userId, videoId, 1);
            } else {
                postStatMapper.decrementLikeCount(videoId);
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("点赞MQ消费失败: msg={}", msg, e);
            handleNack(channel, deliveryTag);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @RabbitListener(queues = MqConstants.QUEUE_COIN, concurrency = "3-5")
    public void handleCoin(String msg, Channel channel,
                           @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            String[] parts = msg.split(":");
            Long userId = Long.valueOf(parts[0]);
            Long videoId = Long.valueOf(parts[1]);
            int amount = Integer.parseInt(parts[2]);

            Coin coin = new Coin();
            coin.setId(snowflakeIdGenerator.nextId());
            coin.setUserId(userId);
            coin.setVideoId(videoId);
            coin.setAmount(amount);
            coin.setCreateTime(LocalDateTime.now());
            coinMapper.insert(coin);

            postStatMapper.incrementCoinCount(videoId, amount);
            createInteractNotification(userId, videoId, 2);

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("投币MQ消费失败: msg={}", msg, e);
            handleNack(channel, deliveryTag);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @RabbitListener(queues = MqConstants.QUEUE_COMMENT, concurrency = "3-5")
    public void handleComment(String msg, Channel channel,
                            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            String[] parts = msg.split(":");
            Long commentId = Long.valueOf(parts[0]);
            Long userId = Long.valueOf(parts[1]);
            Long videoId = Long.valueOf(parts[2]);

            postStatMapper.incrementCommentCount(videoId);

            Map<String, Object> postInfo = postStatMapper.selectOwnerInfo(videoId);
            if (postInfo != null) {
                Long videoOwnerId = Long.valueOf(postInfo.get("user_id").toString());
                if (!videoOwnerId.equals(userId)) {
                    String senderName = null;
                    try {
                        senderName = postStatMapper.selectUserName(userId);
                    } catch (Exception e) {
                        log.warn("获取评论发送者名称失败: userId={}", userId, e);
                    }
                    notificationService.createNotification(videoOwnerId, userId, senderName,
                            4, videoId, commentId,
                            (senderName != null ? senderName : "用户") + " 评论了你的视频");
                }
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("评论MQ消费失败: msg={}", msg, e);
            handleNack(channel, deliveryTag);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @RabbitListener(queues = MqConstants.QUEUE_FAVORITE, concurrency = "3-5")
    public void handleFavorite(String msg, Channel channel,
                               @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            String[] parts = msg.split(":");
            Long userId = Long.valueOf(parts[0]);
            Long videoId = Long.valueOf(parts[1]);
            int status = Integer.parseInt(parts[2]);

            Favorite favorite = new Favorite();
            favorite.setId(snowflakeIdGenerator.nextId());
            favorite.setUserId(userId);
            favorite.setVideoId(videoId);
            favorite.setStatus(status);
            favorite.setCreateTime(LocalDateTime.now());
            favoriteMapper.insert(favorite);

            if (status == 1) {
                postStatMapper.incrementFavoriteCount(videoId);
                createInteractNotification(userId, videoId, 3);
            } else {
                postStatMapper.decrementFavoriteCount(videoId);
            }

            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("收藏MQ消费失败: msg={}", msg, e);
            handleNack(channel, deliveryTag);
        }
    }

    private void createInteractNotification(Long senderId, Long videoId, int type) {
        try {
            Map<String, Object> postInfo = postStatMapper.selectOwnerInfo(videoId);
            if (postInfo == null) {
                return;
            }
            Long videoOwnerId = Long.valueOf(postInfo.get("user_id").toString());
            if (videoOwnerId.equals(senderId)) {
                return;
            }
            String senderName = null;
            try {
                senderName = postStatMapper.selectUserName(senderId);
            } catch (Exception e) {
                log.warn("获取互动通知发送者名称失败: senderId={}", senderId, e);
            }
            String[] typeNames = {"", "赞了", "投币了", "收藏了"};
            String content = (senderName != null ? senderName : "用户") + " " + typeNames[type] + " 你的视频";
            notificationService.createNotification(videoOwnerId, senderId,
                    senderName, type, videoId, null, content);
        } catch (Exception e) {
            log.error("创建互动通知失败: senderId={}, videoId={}, type={}", senderId, videoId, type, e);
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
