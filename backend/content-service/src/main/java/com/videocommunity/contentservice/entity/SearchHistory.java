package com.videocommunity.contentservice.entity;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class SearchHistory implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private Long userId;
    private String keyword;
    private LocalDateTime createTime;
}
