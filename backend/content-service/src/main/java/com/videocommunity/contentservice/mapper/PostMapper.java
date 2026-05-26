package com.videocommunity.contentservice.mapper;

import com.videocommunity.contentservice.entity.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PostMapper {
    int insert(Post post);
    Post selectById(Long id);
    List<Post> selectByIds(@Param("ids") List<Long> ids);
    List<Post> selectByUserId(@Param("userId") Long userId);
    List<Post> selectList(@Param("status") Integer status, @Param("keyword") String keyword);
    List<Post> selectPage(@Param("status") Integer status, @Param("keyword") String keyword,
                           @Param("sortBy") String sortBy, @Param("offset") int offset, @Param("limit") int limit);
    long countByStatus(@Param("status") Integer status, @Param("keyword") String keyword);
    List<Post> selectHotPosts();
    int updateById(Post post);
}
