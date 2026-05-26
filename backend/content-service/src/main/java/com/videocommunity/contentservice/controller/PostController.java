package com.videocommunity.contentservice.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.starter.pathcollect.annotation.LoginCheck;
import com.videocommunity.common.result.Result;
import com.videocommunity.contentservice.dto.PostVO;
import com.videocommunity.contentservice.entity.Post;
import com.videocommunity.contentservice.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/content")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @LoginCheck
    @PostMapping("/upload")
    public Result<Post> upload(
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "tags", required = false) String tags,
            @RequestParam(value = "categoryId", required = false, defaultValue = "0") Integer categoryId,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "images", required = false) MultipartFile[] images,
            HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(postService.upload(userId, title, description, tags, categoryId, content, images));
    }

    @GetMapping("/detail/{id}")
    public Result<PostVO> detail(@PathVariable Long id) {
        PostVO post = postService.getPostDetail(id);
        postService.incrementViewCount(id);
        return Result.ok(post);
    }

    @GetMapping("/list")
    public Result<PageDTO<PostVO>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword) {
        return Result.ok(postService.getPostList(page, size, keyword, "create_time"));
    }

    @GetMapping("/hot")
    public Result<List<PostVO>> hot() {
        return Result.ok(postService.getHotPosts());
    }

    @LoginCheck
    @GetMapping("/my-posts")
    public Result<List<PostVO>> myPosts(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(postService.getMyPosts(userId));
    }

    @PostMapping("/by-ids")
    public Result<List<PostVO>> byIds(@RequestBody Map<String, List<Long>> params) {
        return Result.ok(postService.getPostsByIds(params.get("ids")));
    }

    @GetMapping("/user/{userId}")
    public Result<List<PostVO>> userPosts(@PathVariable Long userId) {
        return Result.ok(postService.getUserPosts(userId));
    }
}
