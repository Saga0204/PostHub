package com.videocommunity.interactservice.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Map;

@Mapper
public interface PostStatMapper {
    void incrementLikeCount(@Param("postId") Long postId);
    void decrementLikeCount(@Param("postId") Long postId);
    void incrementCoinCount(@Param("postId") Long postId, @Param("amount") int amount);
    void incrementCommentCount(@Param("postId") Long postId);
    void incrementFavoriteCount(@Param("postId") Long postId);
    void decrementFavoriteCount(@Param("postId") Long postId);
    Map<String, Object> selectOwnerInfo(@Param("postId") Long postId);
    String selectUserName(@Param("userId") Long userId);
}
