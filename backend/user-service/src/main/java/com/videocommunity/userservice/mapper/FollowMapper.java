package com.videocommunity.userservice.mapper;

import com.videocommunity.userservice.entity.Follow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FollowMapper {
    int insert(Follow follow);
    long countByUserIdAndFollowUserId(@Param("userId") Long userId, @Param("followUserId") Long followUserId);
    int deleteByUserIdAndFollowUserId(@Param("userId") Long userId, @Param("followUserId") Long followUserId);
    List<Follow> selectByUserId(@Param("userId") Long userId);
    List<Follow> selectByFollowUserId(@Param("followUserId") Long followUserId);
}
