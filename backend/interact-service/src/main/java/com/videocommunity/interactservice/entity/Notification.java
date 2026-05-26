package com.videocommunity.interactservice.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class Notification {
    private Long id;
    private Long userId;
    private Long senderId;
    private String senderName;
    private Integer type;
    private Long videoId;
    private Long commentId;
    private String content;
    private Integer isRead;
    private LocalDateTime createTime;
}
