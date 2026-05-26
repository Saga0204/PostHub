package com.videocommunity.interactservice.service;

import com.videocommunity.interactservice.entity.Notification;
import java.util.List;

public interface NotificationService {

    void createNotification(Long userId, Long senderId, String senderName,
                            Integer type, Long videoId, Long commentId, String content);

    List<Notification> getNotifications(Long userId, int page, int size);

    long getUnreadCount(Long userId);

    void markRead(Long id, Long userId);

    void markAllRead(Long userId);
}
