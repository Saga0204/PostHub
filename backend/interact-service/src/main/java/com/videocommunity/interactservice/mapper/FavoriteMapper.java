package com.videocommunity.interactservice.mapper;

import com.videocommunity.interactservice.entity.Favorite;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FavoriteMapper {
    int insert(Favorite favorite);
    List<Favorite> selectByUserId(@Param("userId") Long userId);
    Favorite selectLatest(@Param("userId") Long userId, @Param("videoId") Long videoId);
    List<Favorite> selectByVideoId(@Param("videoId") Long videoId);
}
