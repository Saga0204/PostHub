package com.videocommunity.contentservice.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.videocommunity.common.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserClient {

    private final RestTemplate restTemplate;

    private static final String USER_SERVICE = "http://user-service";

    public Map<String, Object> getUserById(Long userId) {
        try {
            String json = restTemplate.getForObject(
                    USER_SERVICE + "/api/user/info/{id}", String.class, userId);
            Result<Map<String, Object>> result = JSON.parseObject(json,
                    new TypeReference<Result<Map<String, Object>>>() {});
            return result != null && result.getCode() == 200 ? result.getData() : null;
        } catch (Exception e) {
            log.error("获取用户信息失败: userId={}", userId, e);
            return null;
        }
    }

    public Map<Long, Map<String, Object>> getUsersByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            List<Long> idList = new ArrayList<>(ids);
            String json = restTemplate.postForObject(
                    USER_SERVICE + "/api/user/batch", idList, String.class);
            Result<List<Map<String, Object>>> result = JSON.parseObject(json,
                    new TypeReference<Result<List<Map<String, Object>>>>() {});
            Map<Long, Map<String, Object>> map = new HashMap<>();
            if (result != null && result.getCode() == 200 && result.getData() != null) {
                for (Map<String, Object> user : result.getData()) {
                    map.put((Long) user.get("id"), user);
                }
            }
            return map;
        } catch (Exception e) {
            log.error("批量获取用户信息失败: idCount={}", ids.size(), e);
            return Collections.emptyMap();
        }
    }
}
