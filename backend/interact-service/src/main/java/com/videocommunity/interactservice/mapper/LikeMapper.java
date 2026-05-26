package com.videocommunity.interactservice.mapper;

import com.videocommunity.interactservice.entity.Like;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface LikeMapper {
    int insert(Like like);
    List<Like> selectByUserId(@Param("userId") Long userId);
    Like selectLatest(@Param("userId") Long userId, @Param("videoId") Long videoId);
    List<Like> selectByVideoId(@Param("videoId") Long videoId);
}
