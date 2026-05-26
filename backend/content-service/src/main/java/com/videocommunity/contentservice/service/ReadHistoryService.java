package com.videocommunity.contentservice.service;

import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.contentservice.dto.PostVO;

public interface ReadHistoryService {
    void recordRead(Long userId, Long postId, Long readPosition);
    PageDTO<PostVO> getHistory(Long userId, Integer page, Integer size);
}
