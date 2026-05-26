package com.videocommunity.interactservice.mapper;

import com.videocommunity.interactservice.entity.Coin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CoinMapper {
    int insert(Coin coin);
    List<Coin> selectByVideoId(@Param("videoId") Long videoId);
    Coin selectLatest(@Param("userId") Long userId, @Param("videoId") Long videoId);
}
