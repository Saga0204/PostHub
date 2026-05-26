package com.videocommunity.contentservice.config;

import com.videocommunity.contentservice.entity.Post;
import com.videocommunity.contentservice.entity.PostCategory;
import com.videocommunity.contentservice.mapper.PostCategoryMapper;
import com.videocommunity.contentservice.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 缓存预热：启动时加载热门帖子和分类到Redis
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CachePreheater implements CommandLineRunner {

    private final PostMapper postMapper;
    private final PostCategoryMapper postCategoryMapper;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String KEY_POST_HOT = "post:hot";
    private static final String KEY_CATEGORIES = "categories:all";

    @Override
    public void run(String... args) {
        try {
            log.info("开始缓存预热...");

            // 预热热门帖子排行榜（用临时key + RENAME避免启动时的空窗期）
            List<Post> hotPosts = postMapper.selectHotPosts();
            if (hotPosts != null && !hotPosts.isEmpty()) {
                String tempKey = KEY_POST_HOT + ":temp";
                stringRedisTemplate.delete(tempKey);
                for (Post p : hotPosts) {
                    stringRedisTemplate.opsForZSet().add(tempKey,
                            String.valueOf(p.getId()), p.getViewCount());
                    // 从 MySQL 恢复 Redis 计数器（防止 Redis 重启后归零）
                    restoreCounter("video:likeCount:" + p.getId(), p.getLikeCount());
                    restoreCounter("video:coinCount:" + p.getId(), p.getCoinCount());
                    restoreCounter("video:favoriteCount:" + p.getId(), p.getFavoriteCount());
                    restoreCounter("video:commentCount:" + p.getId(), p.getCommentCount());
                    restoreCounter("video:playCount:" + p.getId(), p.getViewCount());
                }
                stringRedisTemplate.rename(tempKey, KEY_POST_HOT);
                log.info("热门帖子排行榜预热完成, 共{}条", hotPosts.size());
            }

            // 预热分类列表
            List<PostCategory> categories = postCategoryMapper.selectAll();
            if (categories != null && !categories.isEmpty()) {
                stringRedisTemplate.opsForValue().set(KEY_CATEGORIES,
                        com.alibaba.fastjson.JSON.toJSONString(categories),
                        60, java.util.concurrent.TimeUnit.MINUTES);
                log.info("分类列表预热完成, 共{}个分类", categories.size());
            }

            log.info("缓存预热全部完成");
        } catch (Exception e) {
            log.error("缓存预热失败", e);
        }
    }

    /**
     * Redis 计数器不存在时才从 MySQL 恢复，避免覆盖已有的实时数据
     */
    private void restoreCounter(String key, long value) {
        Boolean exists = stringRedisTemplate.hasKey(key);
        if (Boolean.FALSE.equals(exists)) {
            stringRedisTemplate.opsForValue().set(key, String.valueOf(value));
        }
    }
}
