package com.videocommunity.interactservice.service.impl;

import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.interactservice.entity.Notification;
import com.videocommunity.interactservice.mapper.NotificationMapper;
import com.videocommunity.interactservice.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationMapper notificationMapper;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String KEY_UNREAD_COUNT = "user:unreadCount:";

    @Override
    public void createNotification(Long userId, Long senderId, String senderName,
                                   Integer type, Long videoId, Long commentId, String content) {
        if (userId.equals(senderId)) {
            return;
        }
        Notification notification = new Notification();
        notification.setId(snowflakeIdGenerator.nextId());
        notification.setUserId(userId);
        notification.setSenderId(senderId);
        notification.setSenderName(senderName);
        notification.setType(type);
        notification.setVideoId(videoId);
        notification.setCommentId(commentId);
        notification.setContent(content);
        notification.setIsRead(0);
        notification.setCreateTime(LocalDateTime.now());
        notificationMapper.insert(notification);

        // Redis unread count increment
        stringRedisTemplate.opsForValue().increment(KEY_UNREAD_COUNT + userId);
    }

    @Override
    public List<Notification> getNotifications(Long userId, int page, int size) {
        int offset = (page - 1) * size;
        return notificationMapper.selectByUserId(userId, offset, size);
    }

    @Override
    public long getUnreadCount(Long userId) {
        String countStr = stringRedisTemplate.opsForValue().get(KEY_UNREAD_COUNT + userId);
        if (countStr != null) {
            return Long.parseLong(countStr);
        }
        // Fallback to DB if Redis key doesn't exist
        return notificationMapper.countUnread(userId);
    }

    @Override
    public void markRead(Long id, Long userId) {
        notificationMapper.updateRead(id, userId);
        stringRedisTemplate.opsForValue().decrement(KEY_UNREAD_COUNT + userId);
    }

    @Override
    public void markAllRead(Long userId) {
        notificationMapper.readAll(userId);
        stringRedisTemplate.opsForValue().set(KEY_UNREAD_COUNT + userId, "0");
    }
}
