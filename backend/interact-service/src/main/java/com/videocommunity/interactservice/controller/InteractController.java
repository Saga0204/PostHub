package com.videocommunity.interactservice.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.starter.pathcollect.annotation.LoginCheck;
import com.videocommunity.common.result.Result;
import com.videocommunity.interactservice.entity.Comment;
import com.videocommunity.interactservice.service.InteractService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/interact")
@RequiredArgsConstructor
public class InteractController {

    private final InteractService interactService;

    @LoginCheck
    @PostMapping("/like/{videoId}")
    public Result<Map<String, Object>> like(@PathVariable Long videoId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(interactService.toggleLike(userId, videoId));
    }

    @LoginCheck
    @PostMapping("/coin/{videoId}")
    public Result<Map<String, Object>> coin(@PathVariable Long videoId,
                                             @RequestParam(defaultValue = "1") Integer amount,
                                             HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(interactService.addCoin(userId, videoId, amount));
    }

    @LoginCheck
    @PostMapping("/favorite/{videoId}")
    public Result<Map<String, Object>> favorite(@PathVariable Long videoId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(interactService.toggleFavorite(userId, videoId));
    }

    @LoginCheck
    @PostMapping("/comment")
    public Result<Comment> comment(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        Object vidObj = params.get("contentId") != null ? params.get("contentId") : params.get("videoId");
        Long videoId = Long.valueOf(vidObj.toString());
        Long parentId = params.get("parentId") != null ? Long.valueOf(params.get("parentId").toString()) : null;
        Long replyUserId = params.get("replyUserId") != null ? Long.valueOf(params.get("replyUserId").toString()) : null;
        String content = (String) params.get("content");
        return Result.ok(interactService.addComment(userId, videoId, parentId, replyUserId, content));
    }

    @GetMapping("/comments/{videoId}")
    public Result<PageDTO<Comment>> comments(@PathVariable Long videoId,
                                              @RequestParam(defaultValue = "1") Integer page,
                                              @RequestParam(defaultValue = "10") Integer size) {
        return Result.ok(interactService.getComments(videoId, page, size));
    }

    @LoginCheck
    @GetMapping("/status/{videoId}")
    public Result<Map<String, Object>> status(@PathVariable Long videoId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(interactService.getInteractStatus(userId, videoId));
    }

    @LoginCheck
    @GetMapping("/liked-videos")
    public Result<List<Long>> likedVideos(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(interactService.getUserLikedVideoIds(userId));
    }

    @LoginCheck
    @GetMapping("/favorited-videos")
    public Result<List<Long>> favoritedVideos(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(interactService.getUserFavoritedVideoIds(userId));
    }
}
