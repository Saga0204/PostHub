package com.videocommunity.common.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class RedisIdempotentUtil {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private static final String IDEMPOTENT_PREFIX = "idempotent:";
    private static final long EXPIRE_SECONDS = 10;

    public boolean tryLock(String userId, String bizId) {
        String key = IDEMPOTENT_PREFIX + userId + ":" + bizId;
        Boolean success = stringRedisTemplate.opsForValue()
                .setIfAbsent(key, "1", EXPIRE_SECONDS, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(success);
    }

    public void releaseLock(String userId, String bizId) {
        String key = IDEMPOTENT_PREFIX + userId + ":" + bizId;
        stringRedisTemplate.delete(key);
    }
}
