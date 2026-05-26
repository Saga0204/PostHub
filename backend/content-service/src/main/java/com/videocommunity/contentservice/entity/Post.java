package com.videocommunity.contentservice.entity;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class Post implements Serializable {
    private static final long serialVersionUID = 1L;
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
    private Integer deleted;
}
