package com.videocommunity.userservice.mapper;

import com.videocommunity.userservice.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper {
    int insert(User user);
    User selectById(Long id);
    User selectByUsername(String username);
    List<User> selectByIds(@Param("ids") List<Long> ids);
    int updateById(User user);
    int deleteById(Long id);
}
