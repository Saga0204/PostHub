package com.videocommunity.contentservice.controller;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import com.videocommunity.starter.pathcollect.annotation.LoginCheck;
import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.common.result.Result;
import com.videocommunity.contentservice.dto.PostVO;
import com.videocommunity.contentservice.entity.Post;
import com.videocommunity.contentservice.entity.PostCategory;
import com.videocommunity.contentservice.entity.SearchHistory;
import com.videocommunity.contentservice.mapper.PostCategoryMapper;
import com.videocommunity.contentservice.mapper.PostMapper;
import com.videocommunity.contentservice.mapper.UserInfoMapper;
import com.videocommunity.contentservice.service.BookmarkService;
import com.videocommunity.contentservice.service.PostService;
import com.videocommunity.contentservice.service.ReadHistoryService;
import com.videocommunity.contentservice.service.SearchHistoryService;
import com.alibaba.fastjson.JSON;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/content")
@RequiredArgsConstructor
public class PostExtController {

    private final BookmarkService bookmarkService;
    private final ReadHistoryService readHistoryService;
    private final PostService postService;
    private final SearchHistoryService searchHistoryService;
    private final PostCategoryMapper postCategoryMapper;
    private final PostMapper postMapper;
    private final UserInfoMapper userInfoMapper;
    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    private static final RowMapper<Post> POST_ROW_MAPPER = (rs, rowNum) -> {
        Post p = new Post();
        p.setId(rs.getLong("id"));
        p.setUserId(rs.getLong("user_id"));
        p.setTitle(rs.getString("title"));
        p.setDescription(rs.getString("description"));
        p.setCategoryId(rs.getInt("category_id"));
        p.setContent(rs.getString("content"));
        p.setImages(rs.getString("images"));
        p.setTags(rs.getString("tags"));
        p.setViewCount(rs.getLong("view_count"));
        p.setLikeCount(rs.getLong("like_count"));
        p.setCoinCount(rs.getLong("coin_count"));
        p.setFavoriteCount(rs.getLong("favorite_count"));
        p.setCommentCount(rs.getLong("comment_count"));
        p.setStatus(rs.getInt("status"));
        p.setCreateTime(rs.getTimestamp("create_time").toLocalDateTime());
        p.setUpdateTime(rs.getTimestamp("update_time").toLocalDateTime());
        return p;
    };

    private static final String POST_SELECT_COLUMNS =
            "id, user_id, title, description, category_id, content, images, tags, "
            + "view_count, like_count, coin_count, favorite_count, comment_count, "
            + "status, create_time, update_time";

    @GetMapping("/categories")
    public Result<List<PostCategory>> categories() {
        String cached = stringRedisTemplate.opsForValue().get("categories:all");
        if (cached != null) {
            List<PostCategory> list = JSON.parseArray(cached, PostCategory.class);
            return Result.ok(list);
        }
        List<PostCategory> list = postCategoryMapper.selectAll();
        if (!list.isEmpty()) {
            stringRedisTemplate.opsForValue().set("categories:all",
                    JSON.toJSONString(list), 60, java.util.concurrent.TimeUnit.MINUTES);
        }
        return Result.ok(list);
    }

    @LoginCheck
    @PostMapping("/bookmark/{postId}")
    public Result<Void> addBookmark(@PathVariable Long postId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        bookmarkService.add(userId, postId);
        return Result.ok();
    }

    @LoginCheck
    @DeleteMapping("/bookmark/{postId}")
    public Result<Void> removeBookmark(@PathVariable Long postId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        bookmarkService.remove(userId, postId);
        return Result.ok();
    }

    @LoginCheck
    @GetMapping("/bookmark/list")
    public Result<PageDTO<PostVO>> bookmarkList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(bookmarkService.getList(userId, page, size));
    }

    @LoginCheck
    @GetMapping("/bookmark/check/{postId}")
    public Result<Boolean> checkBookmark(@PathVariable Long postId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(bookmarkService.isBookmarked(userId, postId));
    }

    @LoginCheck
    @PostMapping("/read-history/{postId}")
    public Result<Void> recordReadHistory(@PathVariable Long postId, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        readHistoryService.recordRead(userId, postId, 0L);
        return Result.ok();
    }

    @LoginCheck
    @GetMapping("/read-history")
    public Result<PageDTO<PostVO>> readHistory(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(readHistoryService.getHistory(userId, page, size));
    }

    @GetMapping("/search")
    public Result<PageDTO<PostVO>> search(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "create_time") String sortBy,
            HttpServletRequest request) {
        if (StpUtil.isLogin() && StrUtil.isNotBlank(keyword)) {
            searchHistoryService.saveKeyword(StpUtil.getLoginIdAsLong(), keyword.trim());
        }
        return Result.ok(postService.getPostList(page, size, keyword, sortBy));
    }

    @LoginCheck
    @GetMapping("/search-history")
    public Result<List<SearchHistory>> searchHistory(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.ok(searchHistoryService.getHistory(userId));
    }

    @LoginCheck
    @DeleteMapping("/search-history")
    public Result<Void> clearSearchHistory(HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        searchHistoryService.clearHistory(userId);
        return Result.ok();
    }

    @GetMapping("/recommend")
    public Result<PageDTO<PostVO>> recommend(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest request) {
        if (!StpUtil.isLogin()) {
            return buildHotPage(page, size);
        }
        Long userId = StpUtil.getLoginIdAsLong();

        Set<Long> interactedIds = new HashSet<>();
        Set<String> likedIds = stringRedisTemplate.opsForSet().members("user:likedPosts:" + userId);
        if (likedIds != null) likedIds.forEach(id -> interactedIds.add(Long.valueOf(id)));
        Set<String> favIds = stringRedisTemplate.opsForSet().members("user:favoritedPosts:" + userId);
        if (favIds != null) favIds.forEach(id -> interactedIds.add(Long.valueOf(id)));

        if (interactedIds.isEmpty()) {
            return buildHotPage(page, size);
        }

        List<Post> interactedPosts = postMapper.selectByIds(new ArrayList<>(interactedIds));
        Set<String> tags = new HashSet<>();
        for (Post p : interactedPosts) {
            if (StrUtil.isNotBlank(p.getTags())) {
                for (String t : p.getTags().split("[,，;；\\s]+")) {
                    String trimmed = t.trim();
                    if (!trimmed.isEmpty()) {
                        tags.add(trimmed);
                    }
                }
            }
        }

        if (tags.isEmpty()) {
            return buildHotPage(page, size);
        }

        String inPlaceholders = interactedIds.stream().map(id -> "?").collect(Collectors.joining(","));
        List<String> likeConditions = tags.stream().map(t -> "tags LIKE ?").collect(Collectors.toList());
        String orClause = String.join(" OR ", likeConditions);

        List<Object> baseParams = new ArrayList<>();
        baseParams.addAll(interactedIds);
        baseParams.add(userId);
        for (String tag : tags) {
            baseParams.add("%" + tag + "%");
        }

        String whereClause = "id NOT IN (" + inPlaceholders + ") AND user_id != ? AND (" + orClause + ")";

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_post WHERE status = 1 AND deleted = 0 AND " + whereClause,
                Long.class, baseParams.toArray());

        // 取所有标签匹配的帖子（不分页，后面统一分页）
        List<Post> posts = jdbcTemplate.query(
                "SELECT " + POST_SELECT_COLUMNS + " FROM t_post WHERE status = 1 AND deleted = 0 AND "
                        + whereClause + " ORDER BY view_count DESC",
                POST_ROW_MAPPER, baseParams.toArray());

        List<PostVO> voList = new ArrayList<>(toVOListWithAuthors(posts));

        // 与热门帖子合并，排除已互动和已出现的
        List<PostVO> hotPosts = postService.getHotPosts();
        Set<Long> existingIds = voList.stream()
                .map(PostVO::getId).collect(Collectors.toSet());
        existingIds.addAll(interactedIds);
        existingIds.add(userId);
        for (PostVO hot : hotPosts) {
            if (!existingIds.contains(hot.getId())) {
                voList.add(hot);
                existingIds.add(hot.getId());
            }
        }

        // 统一分页
        int start = (page - 1) * size;
        int end = Math.min(start + size, voList.size());
        List<PostVO> pageList = start < voList.size() ? voList.subList(start, end) : Collections.emptyList();
        total = (long) voList.size();

        return Result.ok(new PageDTO<>((long) page, (long) size, total, pageList));
    }

    @LoginCheck
    @GetMapping("/following")
    public Result<PageDTO<PostVO>> following(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();

        Set<String> followingSet = stringRedisTemplate.opsForSet().members("user:following:" + userId);
        List<Long> followeeIds = new ArrayList<>();
        if (followingSet != null) followingSet.forEach(id -> followeeIds.add(Long.valueOf(id)));

        if (followeeIds.isEmpty()) {
            return Result.ok(new PageDTO<>((long) page, (long) size, 0L, Collections.emptyList()));
        }

        String inPlaceholders = followeeIds.stream().map(id -> "?").collect(Collectors.joining(","));
        String whereClause = "user_id IN (" + inPlaceholders + ") AND status = 1 AND deleted = 0";

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_post WHERE " + whereClause,
                Long.class, followeeIds.toArray());

        int offset = (page - 1) * size;
        List<Object> dataParams = new ArrayList<>(followeeIds);
        dataParams.add(offset);
        dataParams.add(size);

        List<Post> posts = jdbcTemplate.query(
                "SELECT " + POST_SELECT_COLUMNS + " FROM t_post WHERE " + whereClause
                        + " ORDER BY create_time DESC LIMIT ?, ?",
                POST_ROW_MAPPER, dataParams.toArray());

        List<PostVO> voList = toVOListWithAuthors(posts);
        return Result.ok(new PageDTO<>((long) page, (long) size, total != null ? total : 0L, voList));
    }

    @GetMapping("/category/{categoryId}")
    public Result<PageDTO<PostVO>> categoryPosts(
            @PathVariable Integer categoryId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_post WHERE category_id = ? AND status = 1 AND deleted = 0",
                Long.class, categoryId);

        int offset = (page - 1) * size;
        List<Post> posts = jdbcTemplate.query(
                "SELECT " + POST_SELECT_COLUMNS + " FROM t_post "
                        + "WHERE category_id = ? AND status = 1 AND deleted = 0 "
                        + "ORDER BY create_time DESC LIMIT ?, ?",
                POST_ROW_MAPPER, categoryId, offset, size);

        List<PostVO> voList = toVOListWithAuthors(posts);
        return Result.ok(new PageDTO<>((long) page, (long) size, total != null ? total : 0L, voList));
    }

    private Result<PageDTO<PostVO>> buildHotPage(Integer page, Integer size) {
        List<PostVO> hotPosts = postService.getHotPosts();
        int offset = (page - 1) * size;
        List<PostVO> pageRecords = hotPosts.stream()
                .skip(offset).limit(size).collect(Collectors.toList());
        return Result.ok(new PageDTO<>((long) page, (long) size,
                (long) hotPosts.size(), pageRecords));
    }

    private List<PostVO> toVOListWithAuthors(List<Post> posts) {
        if (posts.isEmpty()) return Collections.emptyList();
        Set<Long> userIds = posts.stream().map(Post::getUserId).collect(Collectors.toSet());
        Map<Long, Map<String, Object>> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<Map<String, Object>> users = userInfoMapper.selectByIds(new ArrayList<>(userIds));
            for (Map<String, Object> u : users) {
                userMap.put((Long) u.get("id"), u);
            }
        }
        return posts.stream().map(p -> {
            PostVO vo = new PostVO();
            vo.setId(p.getId());
            vo.setUserId(p.getUserId());
            vo.setTitle(p.getTitle());
            vo.setDescription(p.getDescription());
            vo.setCategoryId(p.getCategoryId());
            vo.setContent(p.getContent());
            vo.setImages(p.getImages());
            vo.setTags(p.getTags());
            vo.setViewCount(p.getViewCount());
            vo.setLikeCount(p.getLikeCount());
            vo.setCoinCount(p.getCoinCount());
            vo.setFavoriteCount(p.getFavoriteCount());
            vo.setCommentCount(p.getCommentCount());
            vo.setStatus(p.getStatus());
            vo.setCreateTime(p.getCreateTime());
            vo.setUpdateTime(p.getUpdateTime());
            Map<String, Object> user = userMap.get(p.getUserId());
            if (user != null) {
                vo.setAuthorName((String) user.get("username"));
                vo.setAuthorNickname((String) user.get("nickname"));
                vo.setAuthorAvatar((String) user.get("avatar"));
            }
            return vo;
        }).collect(Collectors.toList());
    }
}
