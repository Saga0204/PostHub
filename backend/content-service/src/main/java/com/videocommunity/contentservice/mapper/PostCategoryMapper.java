package com.videocommunity.contentservice.mapper;

import com.videocommunity.contentservice.entity.PostCategory;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface PostCategoryMapper {
    List<PostCategory> selectAll();
}
