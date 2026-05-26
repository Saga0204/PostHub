package com.videocommunity.interactservice.service;

import com.videocommunity.common.constant.RedisConstants;
import com.videocommunity.interactservice.entity.Favorite;
import com.videocommunity.interactservice.entity.Like;
import com.videocommunity.interactservice.mapper.CoinMapper;
import com.videocommunity.interactservice.mapper.FavoriteMapper;
import com.videocommunity.interactservice.mapper.LikeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * MySQL → Redis 互动数据恢复。
 * Redis重启后，首次互动操作触发懒恢复。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InteractRecoveryService {

    private final StringRedisTemplate stringRedisTemplate;
    private final RedissonClient redissonClient;
    private final LikeMapper likeMapper;
    private final CoinMapper coinMapper;
    private final FavoriteMapper favoriteMapper;

    public void restoreLikeIfNeeded(Long videoId) {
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
                log.info("从MySQL恢复点赞数据: videoId={}, 共{}条", videoId, likes.size());
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public void restoreCoinIfNeeded(Long videoId) {
        String coinKey = "user:coin:video:" + videoId;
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
            List<com.videocommunity.interactservice.entity.Coin> coins = coinMapper.selectByVideoId(videoId);
            if (coins != null && !coins.isEmpty()) {
                for (com.videocommunity.interactservice.entity.Coin c : coins) {
                    stringRedisTemplate.opsForHash().put(coinKey, String.valueOf(c.getUserId()), String.valueOf(c.getAmount()));
                }
                String countKey = RedisConstants.KEY_VIDEO_COIN_COUNT + videoId;
                long total = coins.stream().mapToLong(com.videocommunity.interactservice.entity.Coin::getAmount).sum();
                stringRedisTemplate.opsForValue().setIfAbsent(countKey, String.valueOf(total));
                log.info("从MySQL恢复投币数据: videoId={}, 共{}条", videoId, coins.size());
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public void restoreFavoriteIfNeeded(Long videoId) {
        String favKey = "user:favorite:video:" + videoId;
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
            List<Favorite> favorites = favoriteMapper.selectByVideoId(videoId);
            if (favorites != null && !favorites.isEmpty()) {
                for (Favorite f : favorites) {
                    stringRedisTemplate.opsForSet().add(favKey, String.valueOf(f.getUserId()));
                    stringRedisTemplate.opsForSet().add("user:favoritedPosts:" + f.getUserId(), String.valueOf(videoId));
                }
                String countKey = RedisConstants.KEY_VIDEO_FAVORITE_COUNT + videoId;
                stringRedisTemplate.opsForValue().setIfAbsent(countKey, String.valueOf(favorites.size()));
                log.info("从MySQL恢复收藏数据: videoId={}, 共{}条", videoId, favorites.size());
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
