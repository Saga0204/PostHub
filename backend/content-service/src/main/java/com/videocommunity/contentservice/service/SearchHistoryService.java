package com.videocommunity.contentservice.service;

import com.videocommunity.contentservice.entity.SearchHistory;

import java.util.List;

public interface SearchHistoryService {
    void saveKeyword(Long userId, String keyword);
    List<SearchHistory> getHistory(Long userId);
    void clearHistory(Long userId);
}
