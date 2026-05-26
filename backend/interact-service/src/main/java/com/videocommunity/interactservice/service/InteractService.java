package com.videocommunity.interactservice.service;

import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.interactservice.entity.Comment;

import java.util.List;
import java.util.Map;

public interface InteractService {
    Map<String, Object> toggleLike(Long userId, Long videoId);
    Map<String, Object> addCoin(Long userId, Long videoId, Integer amount);
    Map<String, Object> toggleFavorite(Long userId, Long videoId);
    Comment addComment(Long userId, Long videoId, Long parentId, Long replyUserId, String content);
    PageDTO<Comment> getComments(Long videoId, Integer page, Integer size);
    Map<String, Object> getInteractStatus(Long userId, Long videoId);
    List<Long> getUserLikedVideoIds(Long userId);
    List<Long> getUserFavoritedVideoIds(Long userId);
}
