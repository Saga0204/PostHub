package com.videocommunity.interactservice.service.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.videocommunity.common.constant.MqConstants;
import com.videocommunity.common.constant.RedisConstants;
import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.common.exception.BusinessException;
import com.videocommunity.common.utils.RedisIdempotentUtil;
import com.videocommunity.common.utils.SnowflakeIdGenerator;
import com.videocommunity.interactservice.entity.*;
import com.videocommunity.interactservice.mapper.*;
import com.videocommunity.interactservice.service.InteractService;
import com.videocommunity.interactservice.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class InteractServiceImpl implements InteractService {

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisIdempotentUtil redisIdempotentUtil;
    private final RedissonClient redissonClient;
    private final RabbitTemplate rabbitTemplate;
    private final LikeMapper likeMapper;
    private final CoinMapper coinMapper;
    private final FavoriteMapper favoriteMapper;
    private final CommentMapper commentMapper;
    private final SnowflakeIdGenerator snowflakeIdGenerator;
    private final NotificationService notificationService;

    // KEYS[1] = like set key, KEYS[2] = count key, KEYS[3] = user liked posts inverse index
    private static final String LIKE_LUA =
            "local key = KEYS[1] " +
            "local countKey = KEYS[2] " +
            "local inverseKey = KEYS[3] " +
            "local userId = ARGV[1] " +
            "local postId = ARGV[2] " +
            "local exists = redis.call('SISMEMBER', key, userId) " +
            "if exists == 1 then " +
            "  redis.call('SREM', key, userId) " +
            "  redis.call('DECR', countKey) " +
            "  redis.call('SREM', inverseKey, postId) " +
            "  return 0 " +
            "else " +
            "  redis.call('SADD', key, userId) " +
            "  redis.call('INCR', countKey) " +
            "  redis.call('SADD', inverseKey, postId) " +
            "  return 1 " +
            "end";

    private static final String COIN_LUA =
            "local key = KEYS[1] " +
            "local countKey = KEYS[2] " +
            "local userId = ARGV[1] " +
            "local amount = tonumber(ARGV[2]) " +
            "local total = redis.call('HINCRBY', key, userId, amount) " +
            "if total > 2 then " +
            "  redis.call('HINCRBY', key, userId, -amount) " +
            "  return -1 " +
            "else " +
            "  redis.call('INCRBY', countKey, amount) " +
            "  return total " +
            "end";

    // KEYS[1] = favorite set key, KEYS[2] = count key, KEYS[3] = user favorited posts inverse index
    private static final String FAVORITE_LUA =
            "local key = KEYS[1] " +
            "local countKey = KEYS[2] " +
            "local inverseKey = KEYS[3] " +
            "local userId = ARGV[1] " +
            "local postId = ARGV[2] " +
            "local exists = redis.call('SISMEMBER', key, userId) " +
            "if exists == 1 then " +
            "  redis.call('SREM', key, userId) " +
            "  redis.call('DECR', countKey) " +
            "  redis.call('SREM', inverseKey, postId) " +
            "  return 0 " +
            "else " +
            "  redis.call('SADD', key, userId) " +
            "  redis.call('INCR', countKey) " +
            "  redis.call('SADD', inverseKey, postId) " +
            "  return 1 " +
            "end";

    /**
     * Redis重启后 like Set 丢失，从 MySQL 恢复，避免 Lua 脚本把已有点赞判为未点赞
     */
    private void restoreLikeSetIfNeeded(Long videoId) {
        String likeKey = RedisConstants.KEY_USER_LIKE + "video:" + videoId;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(likeKey))) {
            return;
        }
        String lockKey = "restore:like:" + videoId;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            lock.lock(5, TimeUnit.SECONDS);
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(likeKey))) {
                return;
            }
            List<Like> likes = likeMapper.selectByVideoId(videoId);
            if (likes != null && !likes.isEmpty()) {
                for (Like like : likes) {
                    stringRedisTemplate.opsForSet().add(likeKey, String.valueOf(like.getUserId()));
                    stringRedisTemplate.opsForSet().add("user:likedPosts:" + like.getUserId(), String.valueOf(videoId));
                }
                String countKey = RedisConstants.KEY_VIDEO_LIKE_COUNT + videoId;
                stringRedisTemplate.opsForValue().setIfAbsent(countKey, String.valueOf(likes.size()));
                log.info("从MySQL恢复点赞Set: videoId={}, 共{}条", videoId, likes.size());
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * Redis重启后 favorite Set 丢失，从 MySQL 恢复
     */
    private void restoreFavoriteSetIfNeeded(Long videoId) {
        String favKey = RedisConstants.KEY_USER_FAVORITE + "video:" + videoId;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(favKey))) {
            return;
        }
        String lockKey = "restore:favorite:" + videoId;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            lock.lock(5, TimeUnit.SECONDS);
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(favKey))) {
                return;
            }
            List<Favorite> favs = favoriteMapper.selectByVideoId(videoId);
            if (favs != null && !favs.isEmpty()) {
                for (Favorite f : favs) {
                    stringRedisTemplate.opsForSet().add(favKey, String.valueOf(f.getUserId()));
                    stringRedisTemplate.opsForSet().add("user:favoritedPosts:" + f.getUserId(), String.valueOf(videoId));
                }
                String countKey = RedisConstants.KEY_VIDEO_FAVORITE_COUNT + videoId;
                stringRedisTemplate.opsForValue().setIfAbsent(countKey, String.valueOf(favs.size()));
                log.info("从MySQL恢复收藏Set: videoId={}, 共{}条", videoId, favs.size());
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * Redis重启后 coin Hash 丢失，从 MySQL 恢复该用户投币记录，避免突破每人2币限制
     */
    private void restoreCoinHashIfNeeded(Long userId, Long videoId) {
        String coinKey = RedisConstants.KEY_USER_COIN + "video:" + videoId;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(coinKey))) {
            return;
        }
        String lockKey = "restore:coin:" + videoId;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            lock.lock(5, TimeUnit.SECONDS);
            if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(coinKey))) {
                return;
            }
            List<Coin> coins = coinMapper.selectByVideoId(videoId);
            if (coins != null && !coins.isEmpty()) {
                int totalAmount = 0;
                for (Coin c : coins) {
                    stringRedisTemplate.opsForHash().put(coinKey,
                            String.valueOf(c.getUserId()), String.valueOf(c.getAmount()));
                    totalAmount += c.getAmount();
                }
                String countKey = RedisConstants.KEY_VIDEO_COIN_COUNT + videoId;
                stringRedisTemplate.opsForValue().setIfAbsent(countKey, String.valueOf(totalAmount));
                log.info("从MySQL恢复投币Hash: videoId={}, 共{}条记录", videoId, coins.size());
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    public Map<String, Object> toggleLike(Long userId, Long videoId) {
        String idempotentKey = "like:" + userId + ":" + videoId;
        if (!redisIdempotentUtil.tryLock(String.valueOf(userId), idempotentKey)) {
            throw new BusinessException("请勿重复操作");
        }
        try {
            restoreLikeSetIfNeeded(videoId);
            String likeKey = RedisConstants.KEY_USER_LIKE + "video:" + videoId;
            String countKey = RedisConstants.KEY_VIDEO_LIKE_COUNT + videoId;
            String inverseKey = "user:likedPosts:" + userId;
            DefaultRedisScript<Long> script = new DefaultRedisScript<>(LIKE_LUA, Long.class);
            Long result = stringRedisTemplate.execute(script,
                    Arrays.asList(likeKey, countKey, inverseKey),
                    String.valueOf(userId), String.valueOf(videoId));

            boolean liked = result != null && result == 1;
            // 每次操作续期 TTL（90天），活跃用户 Set 永不过期
            stringRedisTemplate.expire(inverseKey, 90, java.util.concurrent.TimeUnit.DAYS);
            rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_INTERACT,
                    MqConstants.ROUTING_LIKE,
                    userId + ":" + videoId + ":" + (liked ? 1 : 0));

            Map<String, Object> map = new HashMap<>();
            map.put("liked", liked);
            String cnt = stringRedisTemplate.opsForValue().get(countKey);
            map.put("count", cnt != null ? Long.parseLong(cnt) : 0L);
            return map;
        } finally {
            redisIdempotentUtil.releaseLock(String.valueOf(userId), idempotentKey);
        }
    }

    @Override
    public Map<String, Object> addCoin(Long userId, Long videoId, Integer amount) {
        if (amount == null || amount < 1 || amount > 2) {
            throw new BusinessException("投币数量仅支持1或2");
        }
        String idempotentKey = "coin:" + userId + ":" + videoId;
        if (!redisIdempotentUtil.tryLock(String.valueOf(userId), idempotentKey)) {
            throw new BusinessException("请勿重复操作");
        }
        try {
            restoreCoinHashIfNeeded(userId, videoId);
            String coinKey = RedisConstants.KEY_USER_COIN + "video:" + videoId;
            String countKey = RedisConstants.KEY_VIDEO_COIN_COUNT + videoId;
            DefaultRedisScript<Long> script = new DefaultRedisScript<>(COIN_LUA, Long.class);
            Long result = stringRedisTemplate.execute(script,
                    Arrays.asList(coinKey, countKey), String.valueOf(userId), String.valueOf(amount));

            if (result == null || result == -1) {
                throw new BusinessException("您已投币2枚，无法继续投币");
            }
            rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_INTERACT,
                    MqConstants.ROUTING_COIN, userId + ":" + videoId + ":" + amount);

            Map<String, Object> map = new HashMap<>();
            map.put("totalCoins", result);
            String ccnt = stringRedisTemplate.opsForValue().get(countKey);
            map.put("count", ccnt != null ? Long.parseLong(ccnt) : 0L);
            return map;
        } finally {
            redisIdempotentUtil.releaseLock(String.valueOf(userId), idempotentKey);
        }
    }

    @Override
    public Map<String, Object> toggleFavorite(Long userId, Long videoId) {
        String idempotentKey = "favorite:" + userId + ":" + videoId;
        if (!redisIdempotentUtil.tryLock(String.valueOf(userId), idempotentKey)) {
            throw new BusinessException("请勿重复操作");
        }
        try {
            restoreFavoriteSetIfNeeded(videoId);
            String favKey = RedisConstants.KEY_USER_FAVORITE + "video:" + videoId;
            String countKey = RedisConstants.KEY_VIDEO_FAVORITE_COUNT + videoId;
            String inverseKey = "user:favoritedPosts:" + userId;
            DefaultRedisScript<Long> script = new DefaultRedisScript<>(FAVORITE_LUA, Long.class);
            Long result = stringRedisTemplate.execute(script,
                    Arrays.asList(favKey, countKey, inverseKey),
                    String.valueOf(userId), String.valueOf(videoId));

            boolean favorited = result != null && result == 1;
            stringRedisTemplate.expire(inverseKey, 90, java.util.concurrent.TimeUnit.DAYS);
            rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_INTERACT,
                    MqConstants.ROUTING_FAVORITE,
                    userId + ":" + videoId + ":" + (favorited ? 1 : 0));

            Map<String, Object> map = new HashMap<>();
            map.put("favorited", favorited);
            String fcnt = stringRedisTemplate.opsForValue().get(countKey);
            map.put("count", fcnt != null ? Long.parseLong(fcnt) : 0L);
            return map;
        } finally {
            redisIdempotentUtil.releaseLock(String.valueOf(userId), idempotentKey);
        }
    }

    @Override
    public Comment addComment(Long userId, Long videoId, Long parentId,
                              Long replyUserId, String content) {
        if (StrUtil.isBlank(content)) {
            throw new BusinessException("评论内容不能为空");
        }
        if (content.length() > 500) {
            throw new BusinessException("评论内容不能超过500字");
        }
        Comment comment = new Comment();
        comment.setId(snowflakeIdGenerator.nextId());
        comment.setUserId(userId);
        comment.setVideoId(videoId);
        comment.setParentId(parentId != null ? parentId : 0L);
        comment.setReplyUserId(replyUserId != null ? replyUserId : 0L);
        comment.setContent(content);
        comment.setDeleted(0);
        comment.setCreateTime(LocalDateTime.now());
        commentMapper.insert(comment);

        // 删除首页评论缓存，保证新评论立刻可见
        stringRedisTemplate.delete("comments:page1:" + videoId);

        stringRedisTemplate.opsForValue().increment(
                RedisConstants.KEY_VIDEO_COMMENT_COUNT + videoId);

        try {
            rabbitTemplate.convertAndSend(MqConstants.EXCHANGE_INTERACT,
                    MqConstants.ROUTING_COMMENT, comment.getId() + ":" + userId + ":" + videoId);
        } catch (Exception e) {
            log.error("评论MQ消息发送失败: commentId={}", comment.getId(), e);
        }
        return comment;
    }

    @Override
    public PageDTO<Comment> getComments(Long videoId, Integer page, Integer size) {
        // 首页评论缓存 Redis（TTL 5分钟），有新评论时删除缓存
        if (page == 1) {
            String cacheKey = "comments:page1:" + videoId;
            String cached = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return JSON.parseObject(cached, new TypeReference<PageDTO<Comment>>() {});
            }
            PageDTO<Comment> result = queryCommentsFromDB(videoId, page, size);
            stringRedisTemplate.opsForValue().set(cacheKey,
                    JSON.toJSONString(result), 5, java.util.concurrent.TimeUnit.MINUTES);
            return result;
        }
        return queryCommentsFromDB(videoId, page, size);
    }

    private PageDTO<Comment> queryCommentsFromDB(Long videoId, Integer page, Integer size) {
        int offset = (page - 1) * size;
        List<Comment> records = commentMapper.selectByVideoId(videoId, 0L, offset, size);
        long total = commentMapper.countByVideoId(videoId, 0L);
        return new PageDTO<>((long) page, (long) size, total, records);
    }

    @Override
    public Map<String, Object> getInteractStatus(Long userId, Long videoId) {
        Map<String, Object> status = new HashMap<>();
        Boolean liked = stringRedisTemplate.opsForSet()
                .isMember(RedisConstants.KEY_USER_LIKE + "video:" + videoId, String.valueOf(userId));
        Boolean favorited = stringRedisTemplate.opsForSet()
                .isMember(RedisConstants.KEY_USER_FAVORITE + "video:" + videoId, String.valueOf(userId));
        Object coinAmount = stringRedisTemplate.opsForHash()
                .get(RedisConstants.KEY_USER_COIN + "video:" + videoId, String.valueOf(userId));

        // Fallback to MySQL if Redis miss
        if (liked == null || !liked) {
            Like dbLike = likeMapper.selectLatest(userId, videoId);
            liked = dbLike != null && dbLike.getStatus() != null && dbLike.getStatus() == 1;
        }
        if (favorited == null || !favorited) {
            Favorite dbFav = favoriteMapper.selectLatest(userId, videoId);
            favorited = dbFav != null && dbFav.getStatus() != null && dbFav.getStatus() == 1;
        }
        if (coinAmount == null) {
            Coin dbCoin = coinMapper.selectLatest(userId, videoId);
            coinAmount = dbCoin != null ? dbCoin.getAmount() : 0;
        }

        status.put("liked", liked);
        status.put("favorited", favorited);
        status.put("coinAmount", coinAmount != null ? Integer.valueOf(coinAmount.toString()) : 0);

        String likeCountStr = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_LIKE_COUNT + videoId);
        String coinCountStr = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_COIN_COUNT + videoId);
        String favCountStr = stringRedisTemplate.opsForValue().get(RedisConstants.KEY_VIDEO_FAVORITE_COUNT + videoId);
        status.put("likeCount", likeCountStr != null ? Long.parseLong(likeCountStr) : 0L);
        status.put("coinCount", coinCountStr != null ? Long.parseLong(coinCountStr) : 0L);
        status.put("favoriteCount", favCountStr != null ? Long.parseLong(favCountStr) : 0L);
        return status;
    }

    @Override
    public List<Long> getUserLikedVideoIds(Long userId) {
        Set<String> members = stringRedisTemplate.opsForSet()
                .members("user:likedPosts:" + userId);
        if (members != null && !members.isEmpty()) {
            return members.stream().map(Long::valueOf).collect(java.util.stream.Collectors.toList());
        }
        // Redis miss → MySQL 回源（TTL 过期后从这里恢复）
        List<Like> likes = likeMapper.selectByUserId(userId);
        return likes.stream().map(Like::getVideoId).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public List<Long> getUserFavoritedVideoIds(Long userId) {
        Set<String> members = stringRedisTemplate.opsForSet()
                .members("user:favoritedPosts:" + userId);
        if (members != null && !members.isEmpty()) {
            return members.stream().map(Long::valueOf).collect(java.util.stream.Collectors.toList());
        }
        // Redis miss → MySQL 回源
        List<Favorite> favs = favoriteMapper.selectByUserId(userId);
        return favs.stream().map(Favorite::getVideoId).collect(java.util.stream.Collectors.toList());
    }
}
