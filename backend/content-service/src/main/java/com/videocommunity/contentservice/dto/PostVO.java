package com.videocommunity.contentservice.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PostVO {
    private Long id;
    private Long userId;
    private String title;
    private String description;
    private Integer categoryId;
    private String content;
    private String images;
    private String tags;
    private Long viewCount;
    private Long likeCount;
    private Long coinCount;
    private Long favoriteCount;
    private Long commentCount;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    // Author info
    private String authorName;
    private String authorNickname;
    private String authorAvatar;
}
