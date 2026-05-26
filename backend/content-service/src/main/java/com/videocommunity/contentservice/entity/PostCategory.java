package com.videocommunity.contentservice.entity;

import lombok.Data;

import java.io.Serializable;

@Data
public class PostCategory implements Serializable {
    private static final long serialVersionUID = 1L;
    private Integer id;
    private String name;
    private Integer sortOrder;
}
