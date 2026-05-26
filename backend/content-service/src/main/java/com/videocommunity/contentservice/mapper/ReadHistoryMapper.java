package com.videocommunity.contentservice.mapper;

import com.videocommunity.contentservice.entity.ReadHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ReadHistoryMapper {
    int insert(ReadHistory h);
    int update(ReadHistory h);
    List<ReadHistory> selectByUserId(@Param("userId") Long userId, @Param("offset") int offset, @Param("limit") int limit);
    ReadHistory selectByUserAndPost(@Param("userId") Long userId, @Param("postId") Long postId);
    long countByUserId(@Param("userId") Long userId);
}
