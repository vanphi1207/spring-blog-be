package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.dto.response.PostResponse;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.mapper.PostMapper;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import me.ihqqq.spring_blog.repository.PostRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceViewCountTest {

    @Mock PostRepository postRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock PostMapper postMapper;

    @InjectMocks PostService postService;

    private static Post post(PostStatus status, long viewCount) {
        Post post = new Post();
        post.setId("p1");
        post.setSlug("hello");
        post.setStatus(status);
        post.setViewCount(viewCount);
        return post;
    }

    @Test
    void incrementsInTheDatabaseWithoutTouchingTheEntity() {
        Post post = post(PostStatus.PUBLISHED, 41);
        when(postRepository.findBySlug("hello")).thenReturn(Optional.of(post));
        when(postMapper.toPostResponse(post)).thenReturn(PostResponse.builder().viewCount(41).build());

        PostResponse response = postService.getPostBySlug("hello");

        verify(postRepository).incrementViewCount("p1");
        // Không được lưu entity: lưu sẽ ghi đè bộ đếm bằng giá trị cũ và làm đổi updatedAt
        verify(postRepository, never()).save(any());
        assertThat(post.getViewCount()).isEqualTo(41);
        // Phản hồi hiển thị lượt xem đã gồm lượt này
        assertThat(response.getViewCount()).isEqualTo(42);
    }

    @Test
    void draftPostsAreNotFoundAndNotCounted() {
        when(postRepository.findBySlug("draft")).thenReturn(Optional.of(post(PostStatus.DRAFT, 0)));

        assertThat(errorCodeOf(() -> postService.getPostBySlug("draft"))).isEqualTo(ErrorCode.POST_NOT_FOUND);

        verify(postRepository, never()).incrementViewCount(anyString());
    }

    @Test
    void unknownSlugIsNotFoundAndNotCounted() {
        when(postRepository.findBySlug("nope")).thenReturn(Optional.empty());

        assertThat(errorCodeOf(() -> postService.getPostBySlug("nope"))).isEqualTo(ErrorCode.POST_NOT_FOUND);

        verify(postRepository, never()).incrementViewCount(anyString());
    }
}