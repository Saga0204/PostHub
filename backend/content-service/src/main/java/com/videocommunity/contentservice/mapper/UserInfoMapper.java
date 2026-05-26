package com.videocommunity.contentservice.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface UserInfoMapper {
    Map<String, Object> selectById(@Param("id") Long id);
    List<Map<String, Object>> selectByIds(@Param("ids") List<Long> ids);
}
