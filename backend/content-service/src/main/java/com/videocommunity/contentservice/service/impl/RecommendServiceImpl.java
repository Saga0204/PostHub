package com.videocommunity.contentservice.service.impl;

import cn.hutool.core.util.StrUtil;
import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.contentservice.dto.PostVO;
import com.videocommunity.contentservice.entity.Post;
import com.videocommunity.contentservice.mapper.PostMapper;
import com.videocommunity.contentservice.service.PostService;
import com.videocommunity.contentservice.service.RecommendService;
import com.videocommunity.contentservice.service.UserClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendServiceImpl implements RecommendService {

    private final PostService postService;
    private final PostMapper postMapper;
    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final UserClient userClient;

    private static final String POST_SELECT_COLUMNS =
            "id, user_id, title, description, category_id, content, images, tags, "
            + "view_count, like_count, coin_count, favorite_count, comment_count, "
            + "status, create_time, update_time";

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

    @Override
    public PageDTO<PostVO> recommend(Long userId, Integer page, Integer size) {
        Set<Long> interactedIds = new HashSet<>();
        Set<String> likedIds = stringRedisTemplate.opsForSet().members("user:likedPosts:" + userId);
        if (likedIds != null) likedIds.forEach(id -> interactedIds.add(Long.valueOf(id)));
        Set<String> favIds = stringRedisTemplate.opsForSet().members("user:favoritedPosts:" + userId);
        if (favIds != null) favIds.forEach(id -> interactedIds.add(Long.valueOf(id)));

        if (interactedIds.isEmpty()) {
            return recommendForGuest(page, size);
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
            return recommendForGuest(page, size);
        }

        // Build tag-based query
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

        List<Post> posts = jdbcTemplate.query(
                "SELECT " + POST_SELECT_COLUMNS + " FROM t_post WHERE status = 1 AND deleted = 0 AND "
                        + whereClause + " ORDER BY view_count DESC",
                POST_ROW_MAPPER, baseParams.toArray());

        List<PostVO> voList = new ArrayList<>(toVOListWithAuthors(posts));

        // Fill with hot posts
        List<PostVO> hotPosts = postService.getHotPosts();
        Set<Long> existingIds = voList.stream().map(PostVO::getId).collect(Collectors.toSet());
        existingIds.addAll(interactedIds);
        existingIds.add(userId);
        for (PostVO hot : hotPosts) {
            if (!existingIds.contains(hot.getId())) {
                voList.add(hot);
                existingIds.add(hot.getId());
            }
        }

        // Paginate in memory
        int start = (page - 1) * size;
        int end = Math.min(start + size, voList.size());
        List<PostVO> pageList = start < voList.size() ? voList.subList(start, end) : Collections.emptyList();

        return new PageDTO<>((long) page, (long) size, (long) voList.size(), pageList);
    }

    @Override
    public PageDTO<PostVO> recommendForGuest(Integer page, Integer size) {
        List<PostVO> hotPosts = postService.getHotPosts();
        int offset = (page - 1) * size;
        List<PostVO> pageRecords = hotPosts.stream()
                .skip(offset).limit(size).collect(Collectors.toList());
        return new PageDTO<>((long) page, (long) size,
                (long) hotPosts.size(), pageRecords);
    }

    private List<PostVO> toVOListWithAuthors(List<Post> posts) {
        if (posts.isEmpty()) return Collections.emptyList();
        Set<Long> userIds = posts.stream().map(Post::getUserId).collect(Collectors.toSet());
        Map<Long, Map<String, Object>> userMap = userIds.isEmpty()
                ? Collections.emptyMap() : userClient.getUsersByIds(userIds);
        return posts.stream().map(p -> buildVO(p, userMap)).collect(Collectors.toList());
    }

    private PostVO buildVO(Post p, Map<Long, Map<String, Object>> userMap) {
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
    }
}
