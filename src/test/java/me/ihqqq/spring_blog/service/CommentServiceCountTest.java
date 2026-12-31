package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.CommentRepository;
import me.ihqqq.spring_blog.repository.PostRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceCountTest {

    @Mock CommentRepository commentRepository;
    @Mock PostRepository postRepository;

    @InjectMocks CommentService commentService;

    private void givenPost(PostStatus status) {
        Post post = new Post();
        post.setStatus(status);
        when(postRepository.findById("p1")).thenReturn(Optional.of(post));
    }

    @Test
    void countsCommentsOfAPublishedPost() {
        givenPost(PostStatus.PUBLISHED);
        when(commentRepository.countByPostId("p1")).thenReturn(3L);

        assertThat(commentService.countCommentsByPost("p1")).isEqualTo(3L);
    }

    @Test
    void draftPostLooksLikeItDoesNotExist() {
        givenPost(PostStatus.DRAFT);

        assertThatThrownBy(() -> commentService.countCommentsByPost("p1"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.POST_NOT_FOUND);
        verify(commentRepository, never()).countByPostId(anyString());
    }
}