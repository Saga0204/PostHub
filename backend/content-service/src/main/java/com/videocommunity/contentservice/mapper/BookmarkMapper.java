package com.videocommunity.contentservice.mapper;

import com.videocommunity.contentservice.entity.Bookmark;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BookmarkMapper {
    int insert(Bookmark b);
    int delete(@Param("userId") Long userId, @Param("postId") Long postId);
    List<Bookmark> selectByUserId(@Param("userId") Long userId, @Param("offset") int offset, @Param("limit") int limit);
    boolean exists(@Param("userId") Long userId, @Param("postId") Long postId);
}
