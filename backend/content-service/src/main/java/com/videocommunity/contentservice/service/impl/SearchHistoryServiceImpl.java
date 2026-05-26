package com.videocommunity.contentservice.service.impl;

import com.videocommunity.contentservice.entity.SearchHistory;
import com.videocommunity.contentservice.mapper.SearchHistoryMapper;
import com.videocommunity.contentservice.service.SearchHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchHistoryServiceImpl implements SearchHistoryService {

    private final SearchHistoryMapper searchHistoryMapper;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String KEY_SEARCH_HISTORY = "user:searchHistory:";
    private static final int MAX_SIZE = 20;

    @Override
    public void saveKeyword(Long userId, String keyword) {
        String key = KEY_SEARCH_HISTORY + userId;
        // Remove duplicate if exists
        stringRedisTemplate.opsForList().remove(key, 1, keyword);
        // LPUSH to front
        stringRedisTemplate.opsForList().leftPush(key, keyword);
        // Trim to max 20
        stringRedisTemplate.opsForList().trim(key, 0, MAX_SIZE - 1);
    }

    @Override
    public List<SearchHistory> getHistory(Long userId) {
        String key = KEY_SEARCH_HISTORY + userId;
        List<String> keywords = stringRedisTemplate.opsForList().range(key, 0, MAX_SIZE - 1);
        List<SearchHistory> result = new ArrayList<>();
        if (keywords != null) {
            for (String kw : keywords) {
                SearchHistory s = new SearchHistory();
                s.setUserId(userId);
                s.setKeyword(kw);
                s.setCreateTime(LocalDateTime.now());
                result.add(s);
            }
        }
        return result;
    }

    @Override
    public void clearHistory(Long userId) {
        String key = KEY_SEARCH_HISTORY + userId;
        stringRedisTemplate.delete(key);
    }
}
