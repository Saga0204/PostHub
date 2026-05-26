package com.videocommunity.userservice.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.videocommunity.common.result.Result;
import com.videocommunity.starter.pathcollect.annotation.LoginCheck;
import com.videocommunity.userservice.entity.User;
import com.videocommunity.userservice.mapper.UserMapper;
import com.videocommunity.userservice.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;
    private final StringRedisTemplate stringRedisTemplate;

    @Value("${user.upload-path}")
    private String uploadPath;

    @PostMapping("/register")
    public Result<User> register(@RequestBody Map<String, String> params) {
        User user = userService.register(
                params.get("username"),
                params.get("password"),
                params.get("nickname")
        );
        user.setPassword(null);
        return Result.ok(user);
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> params) {
        String username = params.get("username");
        String token = userService.login(username, params.get("password"));
        User user = userService.getUserByUsername(username);
        Map<String, Object> map = new HashMap<>();
        map.put("token", token);
        map.put("userId", user.getId());
        map.put("username", user.getUsername());
        map.put("nickname", user.getNickname());
        map.put("avatar", user.getAvatar());
        return Result.ok(map);
    }

    @LoginCheck
    @GetMapping("/profile")
    public Result<User> profile(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(userService.getUserById(userId));
    }

    @LoginCheck
    @PutMapping("/update")
    public Result<?> update(@RequestBody User user, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        user.setId(userId);
        userService.updateUser(user);
        return Result.ok();
    }

    @GetMapping("/info/{id}")
    public Result<User> getUserInfo(@PathVariable Long id) {
        return Result.ok(userService.getUserById(id));
    }

    @PostMapping("/batch")
    public Result<List<Map<String, Object>>> getUserBatch(@RequestBody List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Result.ok(Collections.emptyList());
        }
        List<User> users = userMapper.selectByIds(ids);
        List<Map<String, Object>> result = users.stream().map(u -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", u.getId());
            item.put("username", u.getUsername());
            item.put("nickname", u.getNickname());
            item.put("avatar", u.getAvatar());
            return item;
        }).collect(Collectors.toList());
        return Result.ok(result);
    }

    @LoginCheck
    @PostMapping("/follow/{followUserId}")
    public Result<?> follow(@PathVariable Long followUserId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        userService.follow(userId, followUserId);
        return Result.ok();
    }

    @LoginCheck
    @DeleteMapping("/follow/{followUserId}")
    public Result<?> unfollow(@PathVariable Long followUserId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        userService.unfollow(userId, followUserId);
        return Result.ok();
    }

    @LoginCheck
    @GetMapping("/follow/status/{followUserId}")
    public Result<Boolean> isFollowed(@PathVariable Long followUserId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(userService.isFollowed(userId, followUserId));
    }

    @LoginCheck
    @GetMapping("/following")
    public Result<List<Map<String, Object>>> following(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(userService.getFollowingList(userId));
    }

    @LoginCheck
    @GetMapping("/mutual-follows/{targetUserId}")
    public Result<List<Map<String, Object>>> mutualFollows(@PathVariable Long targetUserId,
                                                            HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(userService.getMutualFollows(userId, targetUserId));
    }

    @LoginCheck
    @GetMapping("/suggested")
    public Result<List<Map<String, Object>>> suggested(@RequestParam(defaultValue = "10") int limit,
                                                        HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(userService.getSuggestedUsers(userId, limit));
    }

    @LoginCheck
    @PostMapping("/avatar")
    public Result<Map<String, String>> uploadAvatar(@RequestParam("file") MultipartFile file,
                                                     HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        if (file == null || file.isEmpty()) {
            return Result.error(400, "请选择文件");
        }
        String originalFilename = file.getOriginalFilename();
        String suffix = originalFilename != null && originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf(".")) : "";
        String filename = "avatar_" + userId + "_" + System.currentTimeMillis() + suffix;
        File dir = new File(uploadPath + "avatar");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File dest = new File(dir, filename);
        try {
            file.transferTo(dest);
        } catch (IOException e) {
            log.error("头像保存失败: {}", e.getMessage());
            return Result.error(500, "头像上传失败");
        }
        String avatarUrl = "avatar/" + filename;

        // Update DB
        User user = new User();
        user.setId(userId);
        user.setAvatar(avatarUrl);
        userService.updateUser(user);

        // Refresh Redis profile cache
        User updated = userService.getUserById(userId);
        updated.setPassword(null);
        String cacheKey = "user:profile:" + userId;
        stringRedisTemplate.opsForValue().set(cacheKey,
                com.alibaba.fastjson.JSON.toJSONString(updated), 30, TimeUnit.MINUTES);

        Map<String, String> result = new HashMap<>();
        result.put("avatar", avatarUrl);
        return Result.ok(result);
    }

    @LoginCheck
    @GetMapping("/followers")
    public Result<List<Map<String, Object>>> followers(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(userService.getFollowerList(userId));
    }
}
