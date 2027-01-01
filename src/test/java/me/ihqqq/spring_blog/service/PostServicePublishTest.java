package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.dto.request.PostRequest;
import me.ihqqq.spring_blog.dto.response.PostResponse;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.mapper.PostMapper;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import me.ihqqq.spring_blog.repository.PostRepository;
import me.ihqqq.spring_blog.validator.CloudinaryUrlValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServicePublishTest {

    @Mock PostRepository postRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock PostMapper postMapper;
    @Mock CloudinaryUrlValidator cloudinaryUrlValidator;

    @InjectMocks PostService postService;

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private Post existing(PostStatus status, LocalDateTime publishedAt) {
        User author = new User();
        author.setUsername("alice");
        Post post = Post.builder()
                .title("Old title").slug("old-title").content("content")
                .status(status).publishedAt(publishedAt).author(author)
                .build();
        post.setId("p1");
        when(postRepository.findById("p1")).thenReturn(Optional.of(post));
        when(postRepository.save(post)).thenReturn(post);
        when(postMapper.toPostResponse(post)).thenReturn(new PostResponse());
        return post;
    }

    private static PostRequest rename() {
        return PostRequest.builder().title("New title").content("content").build();
    }

    @Test
    void firstPublicationIsRecorded() {
        Post post = existing(PostStatus.DRAFT, null);

        postService.publishPost("p1");

        assertThat(post.getPublishedAt()).isNotNull();
    }

    @Test
    void publishingAgainKeepsTheFirstDate() {
        LocalDateTime first = LocalDateTime.of(2026, 1, 1, 8, 0);
        Post post = existing(PostStatus.DRAFT, first);

        postService.publishPost("p1");

        assertThat(post.getPublishedAt()).isEqualTo(first);
    }

    @Test
    void slugStaysAfterAPostHasBeenPublishedEvenIfUnpublished() {
        Post post = existing(PostStatus.DRAFT, LocalDateTime.of(2026, 1, 1, 8, 0));

        postService.updatePost("p1", rename());

        assertThat(post.getSlug()).isEqualTo("old-title");
    }

    @Test
    void slugFollowsTheTitleWhileNeverPublished() {
        Post post = existing(PostStatus.DRAFT, null);

        postService.updatePost("p1", rename());

        assertThat(post.getSlug()).isEqualTo("new-title");
        assertThat(post.getPublishedAt()).isNull();
    }
}
