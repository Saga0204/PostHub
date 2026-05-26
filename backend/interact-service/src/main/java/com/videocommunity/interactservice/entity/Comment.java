package com.videocommunity.interactservice.entity;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class Comment implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private Long userId;
    private Long videoId;
    private Long parentId;
    private Long replyUserId;
    private String content;
    private LocalDateTime createTime;
    private Integer deleted;
    private String username;
    private String avatar;
}
