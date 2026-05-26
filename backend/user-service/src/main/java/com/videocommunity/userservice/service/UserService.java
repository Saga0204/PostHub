package com.videocommunity.userservice.service;

import com.videocommunity.userservice.entity.User;

import java.util.List;
import java.util.Map;

public interface UserService {
    User register(String username, String password, String nickname);
    String login(String username, String password);
    User getUserById(Long id);
    User getUserByUsername(String username);
    void updateUser(User user);
    void follow(Long userId, Long followUserId);
    void unfollow(Long userId, Long followUserId);
    boolean isFollowed(Long userId, Long followUserId);
    List<Map<String, Object>> getFollowingList(Long userId);
    List<Map<String, Object>> getFollowerList(Long userId);
    List<Map<String, Object>> getMutualFollows(Long userId, Long targetUserId);
    List<Map<String, Object>> getSuggestedUsers(Long userId, int limit);
}
