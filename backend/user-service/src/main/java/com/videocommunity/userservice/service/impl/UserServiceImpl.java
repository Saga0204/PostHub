package com.videocommunity.userservice.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.exception.BusinessException;
import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.userservice.entity.Follow;
import com.videocommunity.userservice.entity.User;
import com.videocommunity.userservice.mapper.FollowMapper;
import com.videocommunity.userservice.mapper.UserMapper;
import com.videocommunity.userservice.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final FollowMapper followMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final RabbitTemplate rabbitTemplate;
    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedissonClient redissonClient;

    private static final String KEY_FOLLOWING = "user:following:";
    private static final String KEY_FOLLOWERS = "user:followers:";

    @Override
    @Transactional
    public User register(String username, String password, String nickname) {
        if (StrUtil.isBlank(username) || StrUtil.isBlank(password)) {
            throw new BusinessException("用户名或密码不能为空");
        }
        if (userMapper.selectByUsername(username) != null) {
            throw new BusinessException("用户名已存在");
        }
        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setId(snowflakeIdGenerator.nextId());
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(StrUtil.isNotBlank(nickname) ? nickname : username);
        user.setStatus(1);
        user.setDeleted(0);
        user.setCreateTime(now);
        user.setUpdateTime(now);
        userMapper.insert(user);
        log.info("用户注册成功: {}", username);
        return user;
    }

    @Override
    public String login(String username, String password) {
        User user = userMapper.selectByUsername(username);
        if (user == null) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getStatus() == 0) {
            throw new BusinessException("账号已被禁用");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        StpUtil.login(user.getId());
        StpUtil.getSession().set("username", user.getUsername());
        String token = StpUtil.getTokenValue();
        log.info("用户登录成功: {}", username);
        return token;
    }

    @Override
    public User getUserById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setPassword(null);
        return user;
    }

    @Override
    public void updateUser(User user) {
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
    }

    @Override
    public void follow(Long userId, Long followUserId) {
        if (userId.equals(followUserId)) {
            throw new BusinessException("不能关注自己");
        }
        restoreFollowingSetIfNeeded(userId);
        if (Boolean.TRUE.equals(stringRedisTemplate.opsForSet()
                .isMember(KEY_FOLLOWING + userId, String.valueOf(followUserId)))) {
            throw new BusinessException("已关注该用户");
        }
        // 先写 Redis（真实数据源）
        stringRedisTemplate.opsForSet().add(KEY_FOLLOWING + userId, String.valueOf(followUserId));
        stringRedisTemplate.opsForSet().add(KEY_FOLLOWERS + followUserId, String.valueOf(userId));
        // MQ 异步持久化到 MySQL
        rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_INTERACT,
                MqConstants.ROUTING_FOLLOW,
                userId + ":" + followUserId + ":1");
    }

    @Override
    public void unfollow(Long userId, Long followUserId) {
        restoreFollowingSetIfNeeded(userId);
        // 先更新 Redis
        stringRedisTemplate.opsForSet().remove(KEY_FOLLOWING + userId, String.valueOf(followUserId));
        stringRedisTemplate.opsForSet().remove(KEY_FOLLOWERS + followUserId, String.valueOf(userId));
        // MQ 异步持久化到 MySQL
        rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_INTERACT,
                MqConstants.ROUTING_FOLLOW,
                userId + ":" + followUserId + ":0");
    }

    @Override
    public User getUserByUsername(String username) {
        User user = userMapper.selectByUsername(username);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setPassword(null);
        return user;
    }

    @Override
    public boolean isFollowed(Long userId, Long followUserId) {
        return Boolean.TRUE.equals(stringRedisTemplate.opsForSet()
                .isMember(KEY_FOLLOWING + userId, String.valueOf(followUserId)));
    }

    @Override
    public List<Map<String, Object>> getFollowingList(Long userId) {
        Set<String> followeeIds = stringRedisTemplate.opsForSet().members(KEY_FOLLOWING + userId);
        if (followeeIds == null || followeeIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = followeeIds.stream().map(Long::valueOf).collect(Collectors.toList());
        List<User> users = userMapper.selectByIds(ids);
        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : users) {
            Map<String, Object> item = new HashMap<>();
            item.put("userId", u.getId());
            item.put("username", u.getUsername());
            item.put("nickname", u.getNickname());
            item.put("avatar", u.getAvatar());
            result.add(item);
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getFollowerList(Long userId) {
        Set<String> followerIds = stringRedisTemplate.opsForSet().members(KEY_FOLLOWERS + userId);
        if (followerIds == null || followerIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = followerIds.stream().map(Long::valueOf).collect(Collectors.toList());
        List<User> users = userMapper.selectByIds(ids);
        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : users) {
            Map<String, Object> item = new HashMap<>();
            item.put("userId", u.getId());
            item.put("username", u.getUsername());
            item.put("nickname", u.getNickname());
            item.put("avatar", u.getAvatar());
            result.add(item);
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getMutualFollows(Long userId, Long targetUserId) {
        Set<String> mutualIds = stringRedisTemplate.opsForSet()
                .intersect(KEY_FOLLOWING + userId, KEY_FOLLOWING + targetUserId);
        if (mutualIds == null || mutualIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = mutualIds.stream().map(Long::valueOf).collect(Collectors.toList());
        List<User> users = userMapper.selectByIds(ids);
        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : users) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", u.getId());
            item.put("nickname", u.getNickname());
            item.put("username", u.getUsername());
            item.put("avatar", u.getAvatar());
            result.add(item);
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getSuggestedUsers(Long userId, int limit) {
        // Get my followees from Redis
        Set<String> myFollowees = stringRedisTemplate.opsForSet().members(KEY_FOLLOWING + userId);
        if (myFollowees == null || myFollowees.isEmpty()) {
            // No follows yet - fallback to random users
            return getRandomSuggestedUsers(userId, limit);
        }

        // Collect followees-of-followees with count of mutual connections
        Map<Long, Integer> candidateCount = new HashMap<>();
        Set<String> myFolloweeSet = new HashSet<>(myFollowees);
        for (String followeeId : myFollowees) {
            Set<String> theirFollowees = stringRedisTemplate.opsForSet()
                    .members(KEY_FOLLOWING + followeeId);
            if (theirFollowees == null) continue;
            for (String candidate : theirFollowees) {
                Long cid = Long.valueOf(candidate);
                if (cid.equals(userId) || myFolloweeSet.contains(candidate)) {
                    continue; // skip myself and already followed
                }
                candidateCount.put(cid, candidateCount.getOrDefault(cid, 0) + 1);
            }
        }

        List<Map.Entry<Long, Integer>> sorted = new ArrayList<>(candidateCount.entrySet());
        sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<Map<String, Object>> result = new ArrayList<>();
        int count = 0;
        for (Map.Entry<Long, Integer> entry : sorted) {
            if (count >= limit) break;
            User u = userMapper.selectById(entry.getKey());
            if (u == null) continue;
            Map<String, Object> item = new HashMap<>();
            item.put("id", u.getId());
            item.put("nickname", u.getNickname());
            item.put("username", u.getUsername());
            item.put("avatar", u.getAvatar());
            item.put("mutual_count", entry.getValue());
            result.add(item);
            count++;
        }

        // Fallback: random users not followed
        if (result.size() < limit) {
            Set<Long> existingIds = result.stream()
                    .map(m -> (Long) m.get("id")).collect(Collectors.toSet());
            List<Map<String, Object>> fallback = getRandomSuggestedUsers(userId, limit);
            for (Map<String, Object> row : fallback) {
                Long id = (Long) row.get("id");
                if (!existingIds.contains(id)) {
                    row.put("mutual_count", 0);
                    result.add(row);
                    existingIds.add(id);
                    if (result.size() >= limit) break;
                }
            }
        }

        return result;
    }

    /**
     * Redis中关注数据丢失时，从MySQL恢复
     */
    private void restoreFollowingSetIfNeeded(Long userId) {
        String key = KEY_FOLLOWING + userId;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
            return;
        }
        String lockKey = "restore:following:" + userId;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            lock.lock(5, TimeUnit.SECONDS);
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
                return;
            }
            List<Follow> follows = followMapper.selectByUserId(userId);
            if (follows != null && !follows.isEmpty()) {
                for (Follow f : follows) {
                    stringRedisTemplate.opsForSet().add(key, String.valueOf(f.getFollowUserId()));
                    stringRedisTemplate.opsForSet().add(KEY_FOLLOWERS + f.getFollowUserId(), String.valueOf(userId));
                }
                log.info("从MySQL恢复关注数据: userId={}, 共{}条", userId, follows.size());
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private List<Map<String, Object>> getRandomSuggestedUsers(Long userId, int limit) {
        String sql = "SELECT u.id, u.nickname, u.username, u.avatar " +
                "FROM t_user u " +
                "WHERE u.id != ? " +
                "AND u.id NOT IN (SELECT follow_user_id FROM t_follow WHERE user_id = ?) " +
                "ORDER BY RAND() " +
                "LIMIT ?";
        return jdbcTemplate.queryForList(sql, userId, userId, limit);
    }
}
