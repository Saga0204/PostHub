package com.videocommunity.contentservice.service;

import com.videocommunity.common.dto.PageDTO;
import com.videocommunity.contentservice.dto.PostVO;
import com.videocommunity.contentservice.entity.Post;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface PostService {
    Post upload(Long userId, String title, String description, String tags,
                Integer categoryId, String content, MultipartFile[] images);
    PostVO getPostDetail(Long postId);
    PageDTO<PostVO> getPostList(Integer page, Integer size, String keyword, String sortBy);
    List<PostVO> getHotPosts();
    void incrementViewCount(Long postId);
    List<PostVO> getMyPosts(Long userId);
    List<PostVO> getPostsByIds(List<Long> ids);
    List<PostVO> getUserPosts(Long userId);
}
