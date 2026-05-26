package com.videocommunity.interactservice.mapper;

import com.videocommunity.interactservice.entity.Comment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CommentMapper {
    int insert(Comment comment);
    List<Comment> selectByVideoId(@Param("videoId") Long videoId, @Param("parentId") Long parentId,
                                   @Param("offset") int offset, @Param("limit") int limit);
    long countByVideoId(@Param("videoId") Long videoId, @Param("parentId") Long parentId);
}
