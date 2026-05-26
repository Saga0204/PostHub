package com.videocommunity.interactservice.mapper;

import com.videocommunity.interactservice.entity.Notification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface NotificationMapper {

    int insert(Notification notification);

    List<Notification> selectByUserId(@Param("userId") Long userId,
                                      @Param("offset") int offset,
                                      @Param("limit") int limit);

    long countByUserId(@Param("userId") Long userId);

    long countUnread(@Param("userId") Long userId);

    int updateRead(@Param("id") Long id, @Param("userId") Long userId);

    int readAll(@Param("userId") Long userId);
}
