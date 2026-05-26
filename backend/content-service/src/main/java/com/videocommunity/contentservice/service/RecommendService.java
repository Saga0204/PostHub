package com.videocommunity.contentservice.service;

import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.contentservice.dto.PostVO;

public interface RecommendService {

    PageDTO<PostVO> recommend(Long userId, Integer page, Integer size);

    PageDTO<PostVO> recommendForGuest(Integer page, Integer size);
}
