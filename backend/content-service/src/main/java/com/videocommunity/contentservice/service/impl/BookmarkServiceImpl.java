package com.videocommunity.contentservice.service.impl;

import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.contentservice.dto.PostVO;
import com.videocommunity.contentservice.entity.Post;
import com.videocommunity.contentservice.entity.Bookmark;
import com.videocommunity.contentservice.mapper.BookmarkMapper;
import com.videocommunity.contentservice.mapper.PostMapper;
import com.videocommunity.contentservice.mapper.UserInfoMapper;
import com.videocommunity.contentservice.service.BookmarkService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookmarkServiceImpl implements BookmarkService {

    private final BookmarkMapper bookmarkMapper;
    private final PostMapper postMapper;
    private final UserInfoMapper userInfoMapper;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final StringRedisTemplate stringRedisTemplate;
    private final RabbitTemplate rabbitTemplate;

    private static final String KEY_BOOKMARK = "user:bookmark:";

    @Override
    public void add(Long userId, Long postId) {
        String key = KEY_BOOKMARK + userId;
        // Redis原子操作
        long now = System.currentTimeMillis();
        stringRedisTemplate.opsForZSet().add(key, String.valueOf(postId), now);

        // MQ异步持久化到MySQL
        try {
            rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_VIDEO,
                    MqConstants.ROUTING_BOOKMARK, userId + ":" + postId + ":1");
        } catch (Exception e) {
            // Fallback: 同步写入MySQL
            log.warn("书签MQ发送失败, 同步写入MySQL: userId={}, postId={}", userId, postId);
            if (!bookmarkMapper.exists(userId, postId)) {
                Bookmark b = new Bookmark();
                b.setId(snowflakeIdGenerator.nextId());
                b.setUserId(userId);
                b.setPostId(postId);
                b.setCreateTime(LocalDateTime.now());
                bookmarkMapper.insert(b);
            }
        }
    }

    @Override
    public void remove(Long userId, Long postId) {
        String key = KEY_BOOKMARK + userId;
        stringRedisTemplate.opsForZSet().remove(key, String.valueOf(postId));

        try {
            rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_VIDEO,
                    MqConstants.ROUTING_BOOKMARK, userId + ":" + postId + ":0");
        } catch (Exception e) {
            log.warn("书签删除MQ发送失败, 同步删除MySQL: userId={}, postId={}", userId, postId);
            bookmarkMapper.delete(userId, postId);
        }
    }

    @Override
    public PageDTO<PostVO> getList(Long userId, Integer page, Integer size) {
        String key = KEY_BOOKMARK + userId;
        int offset = (page - 1) * size;
        int end = offset + size - 1;

        Set<String> postIdSet = stringRedisTemplate.opsForZSet()
                .reverseRange(key, offset, end);
        List<Long> postIds = new ArrayList<>();
        if (postIdSet != null) {
            postIds = postIdSet.stream().map(Long::valueOf).collect(Collectors.toList());
        }

        Long total = stringRedisTemplate.opsForZSet().zCard(key);

        if (postIds.isEmpty()) {
            return new PageDTO<>((long) page, (long) size, total != null ? total : 0L, Collections.emptyList());
        }

        List<Post> posts = postMapper.selectByIds(postIds);
        // Preserve ZSet order
        Map<Long, Post> postMap = posts.stream()
                .collect(Collectors.toMap(Post::getId, p -> p, (a, b) -> a));
        Set<Long> userIds = posts.stream().map(Post::getUserId).collect(Collectors.toSet());
        Map<Long, Map<String, Object>> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<Map<String, Object>> users = userInfoMapper.selectByIds(new ArrayList<>(userIds));
            for (Map<String, Object> u : users) {
                userMap.put((Long) u.get("id"), u);
            }
        }

        List<PostVO> voList = new ArrayList<>();
        for (Long id : postIds) {
            Post p = postMap.get(id);
            if (p != null) {
                voList.add(buildVO(p, userMap));
            }
        }
        return new PageDTO<>((long) page, (long) size, total != null ? total : 0L, voList);
    }

    @Override
    public boolean isBookmarked(Long userId, Long postId) {
        Double score = stringRedisTemplate.opsForZSet()
                .score(KEY_BOOKMARK + userId, String.valueOf(postId));
        return score != null;
    }

    private PostVO buildVO(Post p, Map<Long, Map<String, Object>> userMap) {
        PostVO vo = new PostVO();
        vo.setId(p.getId());
        vo.setUserId(p.getUserId());
        vo.setTitle(p.getTitle());
        vo.setDescription(p.getDescription());
        vo.setContent(p.getContent());
        vo.setImages(p.getImages());
        vo.setTags(p.getTags());
        vo.setViewCount(p.getViewCount());
        vo.setLikeCount(p.getLikeCount());
        vo.setCoinCount(p.getCoinCount());
        vo.setFavoriteCount(p.getFavoriteCount());
        vo.setCommentCount(p.getCommentCount());
        vo.setStatus(p.getStatus());
        vo.setCreateTime(p.getCreateTime());
        vo.setUpdateTime(p.getUpdateTime());
        Map<String, Object> user = userMap.get(p.getUserId());
        if (user != null) {
            vo.setAuthorName((String) user.get("username"));
            vo.setAuthorNickname((String) user.get("nickname"));
            vo.setAuthorAvatar((String) user.get("avatar"));
        }
        return vo;
    }
}
