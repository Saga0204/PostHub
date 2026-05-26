package com.videocommunity.contentservice.service;

import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.contentservice.dto.PostVO;

public interface BookmarkService {
    void add(Long userId, Long postId);
    void remove(Long userId, Long postId);
    PageDTO<PostVO> getList(Long userId, Integer page, Integer size);
    boolean isBookmarked(Long userId, Long postId);
}
