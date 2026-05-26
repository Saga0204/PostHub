package com.videocommunity.contentservice.mapper;

import com.videocommunity.contentservice.entity.SearchHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SearchHistoryMapper {
    int insert(SearchHistory s);
    List<SearchHistory> selectByUserId(@Param("userId") Long userId, @Param("offset") int offset, @Param("limit") int limit);
    int deleteByUserId(@Param("userId") Long userId);
}
