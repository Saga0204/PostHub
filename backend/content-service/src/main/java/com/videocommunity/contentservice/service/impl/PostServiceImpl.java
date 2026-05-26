package com.videocommunity.contentservice.service.impl;

import cn.hutool.core.util.StrUtil;
import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.constant.RedisConstants;
import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.common.exception.BusinessException;
import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.contentservice.dto.PostVO;
import com.videocommunity.contentservice.entity.Post;
import com.videocommunity.contentservice.mapper.PostCategoryMapper;
import com.videocommunity.contentservice.mapper.PostMapper;
import com.videocommunity.contentservice.service.PostService;
import com.videocommunity.contentservice.service.UserClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    private final PostMapper postMapper;
    private final UserClient userClient;
    private final PostCategoryMapper postCategoryMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final RedissonClient redissonClient;

    private static final String KEY_POST_HOT = "post:hot";
    private static final String KEY_POST_DETAIL = RedisConstants.KEY_VIDEO_DETAIL;
    private static final long NULL_TTL_SECONDS = 60;
    private static final long CACHE_EXPIRE_BASE = RedisConstants.CACHE_EXPIRE_VIDEO_DETAIL;

    @Value("${content.upload-path}")
    private String uploadPath;

    @Override
    @Transactional
    public Post upload(Long userId, String title, String description, String tags,
                        Integer categoryId, String content, MultipartFile[] images) {
        String imagesJson = saveImages(images);

        LocalDateTime now = LocalDateTime.now();
        Post post = new Post();
        post.setId(snowflakeIdGenerator.nextId());
        post.setUserId(userId);
        post.setTitle(title);
        post.setDescription(description);
        post.setCategoryId(categoryId != null ? categoryId : 0);
        post.setTags(tags);
        post.setContent(content);
        post.setImages(imagesJson);
        post.setViewCount(0L);
        post.setLikeCount(0L);
        post.setCoinCount(0L);
        post.setFavoriteCount(0L);
        post.setCommentCount(0L);
        post.setStatus(1);
        post.setDeleted(0);
        post.setCreateTime(now);
        post.setUpdateTime(now);
        postMapper.insert(post);

        // Add to hot ZSet so new posts appear in the ranking immediately
        stringRedisTemplate.opsForZSet().add(KEY_POST_HOT, String.valueOf(post.getId()), 0);

        log.info("帖子发布成功: postId={}, userId={}", post.getId(), userId);
        return post;
    }

    private static final long MAX_IMAGE_SIZE = 50 * 1024 * 1024; // 50MB
    private static final int MAX_IMAGE_COUNT = 9;

    private String saveImages(MultipartFile[] images) {
        if (images == null || images.length == 0) {
            return "[]";
        }
        if (images.length > MAX_IMAGE_COUNT) {
            throw new BusinessException("最多只能上传" + MAX_IMAGE_COUNT + "张图片");
        }
        List<String> urls = new ArrayList<>();
        for (MultipartFile file : images) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            if (file.getSize() > MAX_IMAGE_SIZE) {
                throw new BusinessException("单张图片不能超过50MB");
            }
            String originalFilename = file.getOriginalFilename();
            String suffix = originalFilename != null && originalFilename.contains(".")
                    ? originalFilename.substring(originalFilename.lastIndexOf(".")) : "";
            String filename = "image_" + UUID.randomUUID().toString().substring(0, 8) + suffix;
            File dir = new File(uploadPath + "image");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File dest = new File(dir, filename);
            try {
                file.transferTo(dest);
                urls.add("image/" + filename);
            } catch (IOException e) {
                log.error("图片保存失败: {}", e.getMessage());
                throw new BusinessException("图片上传失败");
            }
        }
        return com.alibaba.fastjson.JSON.toJSONString(urls);
    }

    @Override
    public PostVO getPostDetail(Long postId) {
        String cacheKey = KEY_POST_DETAIL + postId;
        String cached = stringRedisTemplate.opsForValue().get(cacheKey);

        // Check for NULL marker (cache penetration protection)
        if ("NULL".equals(cached)) {
            throw new BusinessException("帖子不存在或已下架");
        }

        Post post;
        if (StrUtil.isNotBlank(cached)) {
            post = com.alibaba.fastjson.JSON.parseObject(cached, Post.class);
        } else {
            // Cache breakdown protection: distributed lock
            String lockKey = "cache:lock:post:" + postId;
            RLock lock = redissonClient.getLock(lockKey);
            try {
                lock.lock(5, TimeUnit.SECONDS);
                // Double-check cache after acquiring lock
                cached = stringRedisTemplate.opsForValue().get(cacheKey);
                if ("NULL".equals(cached)) {
                    throw new BusinessException("帖子不存在或已下架");
                }
                if (StrUtil.isNotBlank(cached)) {
                    post = com.alibaba.fastjson.JSON.parseObject(cached, Post.class);
                } else {
                    post = postMapper.selectById(postId);
                    if (post == null || post.getStatus() == 0) {
                        // Cache penetration protection: cache NULL marker
                        stringRedisTemplate.opsForValue().set(cacheKey, "NULL",
                                NULL_TTL_SECONDS + ThreadLocalRandom.current().nextInt(10),
                                TimeUnit.SECONDS);
                        throw new BusinessException("帖子不存在或已下架");
                    }
                    stringRedisTemplate.opsForValue().set(cacheKey,
                            com.alibaba.fastjson.JSON.toJSONString(post),
                            cacheExpireWithJitter(CACHE_EXPIRE_BASE),
                            TimeUnit.MINUTES);
                }
            } finally {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        }
        mergeRedisCounts(post);
        return toVO(post);
    }

    /**
     * Add random jitter to TTL to prevent cache avalanche
     */
    private long cacheExpireWithJitter(long baseTtlMinutes) {
        int jitter = ThreadLocalRandom.current().nextInt((int) (baseTtlMinutes / 5));
        return baseTtlMinutes + jitter;
    }

    @Override
    public PageDTO<PostVO> getPostList(Integer page, Integer size, String keyword, String sortBy) {
        int offset = (page - 1) * size;
        List<Post> records = postMapper.selectPage(1, keyword, sortBy, offset, size);
        long total = postMapper.countByStatus(1, keyword);
        records.forEach(this::mergeRedisCounts);
        List<PostVO> voList = toVOList(records);
        return new PageDTO<>((long) page, (long) size, total, voList);
    }

    @Override
    public List<PostVO> getHotPosts() {
        Set<org.springframework.data.redis.core.ZSetOperations.TypedTuple<String>> hotSet =
                stringRedisTemplate.opsForZSet().reverseRangeWithScores(KEY_POST_HOT, 0, 99);
        List<Long> postIds = new ArrayList<>();
        if (hotSet != null && !hotSet.isEmpty()) {
            for (org.springframework.data.redis.core.ZSetOperations.TypedTuple<String> tuple : hotSet) {
                postIds.add(Long.valueOf(tuple.getValue()));
            }
        }
        // Fallback to DB if ZSet is empty
        if (postIds.isEmpty()) {
            List<Post> posts = postMapper.selectHotPosts();
            posts.forEach(this::mergeRedisCounts);
            return toVOList(posts);
        }
        List<Post> posts = postMapper.selectByIds(postIds);
        // Preserve ZSet order
        Map<Long, Post> postMap = posts.stream()
                .collect(Collectors.toMap(Post::getId, p -> p, (a, b) -> a));
        List<Post> ordered = new ArrayList<>();
        for (Long id : postIds) {
            Post p = postMap.get(id);
            if (p != null) {
                ordered.add(p);
            }
        }
        ordered.forEach(this::mergeRedisCounts);
        return toVOList(ordered);
    }

    /**
     * Rebuild hot ranking ZSet every 10 minutes.
     * Uses a temporary key + RENAME to avoid a gap where the ZSet is empty.
     */
    @Scheduled(cron = "0 */10 * * * *")
    public void rebuildHotRanking() {
        try {
            log.info("开始重建热门帖子排行榜...");
            List<Post> hotPosts = postMapper.selectHotPosts();
            String tempKey = KEY_POST_HOT + ":temp";
            stringRedisTemplate.delete(tempKey);
            for (Post p : hotPosts) {
                stringRedisTemplate.opsForZSet().add(tempKey,
                        String.valueOf(p.getId()), p.getViewCount());
            }
            stringRedisTemplate.rename(tempKey, KEY_POST_HOT);
            log.info("热门帖子排行榜重建完成, 共{}条", hotPosts.size());
        } catch (Exception e) {
            log.error("重建热门排行榜失败", e);
        }
    }

    @Override
    @Async("commonThreadPool")
    public void incrementViewCount(Long postId) {
        rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_VIDEO,
                MqConstants.ROUTING_PLAY_COUNT, postId);
    }

    @Override
    public List<PostVO> getMyPosts(Long userId) {
        List<Post> posts = postMapper.selectByUserId(userId);
        return toVOList(posts);
    }

    @Override
    public List<PostVO> getPostsByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<Post> posts = postMapper.selectByIds(ids);
        return toVOList(posts);
    }

    @Override
    public List<PostVO> getUserPosts(Long userId) {
        List<Post> posts = postMapper.selectByUserId(userId);
        return toVOList(posts);
    }

    private void mergeRedisCounts(Post post) {
        String likeCount = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_LIKE_COUNT + post.getId());
        String coinCount = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_COIN_COUNT + post.getId());
        String favCount = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_FAVORITE_COUNT + post.getId());
        String commentCount = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_COMMENT_COUNT + post.getId());
        String viewCount = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_PLAY_COUNT + post.getId());
        // Redis 是真实数据源，直接覆盖
        if (likeCount != null) post.setLikeCount(Long.parseLong(likeCount));
        if (coinCount != null) post.setCoinCount(Long.parseLong(coinCount));
        if (favCount != null) post.setFavoriteCount(Long.parseLong(favCount));
        if (commentCount != null) post.setCommentCount(Long.parseLong(commentCount));
        if (viewCount != null) post.setViewCount(Long.parseLong(viewCount));
    }

    private PostVO toVO(Post post) {
        if (post == null) return null;
        PostVO vo = new PostVO();
        vo.setId(post.getId());
        vo.setUserId(post.getUserId());
        vo.setTitle(post.getTitle());
        vo.setDescription(post.getDescription());
        vo.setCategoryId(post.getCategoryId());
        vo.setContent(post.getContent());
        vo.setImages(post.getImages());
        vo.setTags(post.getTags());
        vo.setViewCount(post.getViewCount());
        vo.setLikeCount(post.getLikeCount());
        vo.setCoinCount(post.getCoinCount());
        vo.setFavoriteCount(post.getFavoriteCount());
        vo.setCommentCount(post.getCommentCount());
        vo.setStatus(post.getStatus());
        vo.setCreateTime(post.getCreateTime());
        vo.setUpdateTime(post.getUpdateTime());

        Map<String, Object> user = userClient.getUserById(post.getUserId());
        if (user != null) {
            vo.setAuthorName((String) user.get("username"));
            vo.setAuthorNickname((String) user.get("nickname"));
            vo.setAuthorAvatar((String) user.get("avatar"));
        }
        return vo;
    }

    private List<PostVO> toVOList(List<Post> posts) {
        if (posts.isEmpty()) return Collections.emptyList();
        Set<Long> userIds = posts.stream().map(Post::getUserId).collect(Collectors.toSet());
        Map<Long, Map<String, Object>> userMap = userIds.isEmpty()
                ? Collections.emptyMap() : userClient.getUsersByIds(userIds);
        return posts.stream().map(p -> {
            PostVO vo = baseVO(p);
            Map<String, Object> user = userMap.get(p.getUserId());
            if (user != null) {
                vo.setAuthorName((String) user.get("username"));
                vo.setAuthorNickname((String) user.get("nickname"));
                vo.setAuthorAvatar((String) user.get("avatar"));
            }
            return vo;
        }).collect(Collectors.toList());
    }

    private PostVO baseVO(Post p) {
        PostVO vo = new PostVO();
        vo.setId(p.getId());
        vo.setUserId(p.getUserId());
        vo.setTitle(p.getTitle());
        vo.setDescription(p.getDescription());
        vo.setCategoryId(p.getCategoryId());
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
        return vo;
    }
}
