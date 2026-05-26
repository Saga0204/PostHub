package com.videocommunity.common.dto;

import lombok.Data;

import java.util.List;

@Data
public class PageDTO<T> {
    private Long page;
    private Long size;
    private Long total;
    private List<T> records;

    public PageDTO() {}

    public PageDTO(Long page, Long size, Long total, List<T> records) {
        this.page = page;
        this.size = size;
        this.total = total;
        this.records = records;
    }
}
