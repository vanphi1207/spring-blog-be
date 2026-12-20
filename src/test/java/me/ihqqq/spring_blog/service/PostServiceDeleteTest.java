package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.CommentRepository;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import me.ihqqq.spring_blog.repository.PostRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceDeleteTest {

    @Mock PostRepository postRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock CommentRepository commentRepository;

    @InjectMocks PostService postService;

    @Test
    void adminDeleteRemovesRelatedDataBeforeThePost() {
        when(postRepository.existsById("p1")).thenReturn(true);

        postService.adminDeletedPost("p1");

        InOrder order = inOrder(postLikeRepository, commentRepository, postRepository);
        order.verify(postLikeRepository).deleteAllByPostId("p1");
        order.verify(commentRepository).bulkDeleteRepliesByPostId("p1");
        order.verify(commentRepository).bulkDeleteByPostId("p1");
        order.verify(postRepository).deleteById("p1");
    }

    @Test
    void adminDeleteOfMissingPostThrowsAndDeletesNothing() {
        when(postRepository.existsById("missing")).thenReturn(false);

        assertThat(errorCodeOf(() -> postService.adminDeletedPost("missing")))
                .isEqualTo(ErrorCode.POST_NOT_FOUND);

        verifyNoInteractions(postLikeRepository, commentRepository);
        verify(postRepository, never()).deleteById(anyString());
    }

    @Test
    void deleteAllByAuthorCleansEveryPostOfThatAuthor() {
        when(postRepository.findIdsByAuthorId("u1")).thenReturn(List.of("p1", "p2"));

        postService.deleteAllByAuthorId("u1");

        for (String postId : List.of("p1", "p2")) {
            InOrder order = inOrder(postLikeRepository, commentRepository, postRepository);
            order.verify(postLikeRepository).deleteAllByPostId(postId);
            order.verify(commentRepository).bulkDeleteRepliesByPostId(postId);
            order.verify(commentRepository).bulkDeleteByPostId(postId);
            order.verify(postRepository).deleteById(postId);
        }
    }

    @Test
    void deleteAllByAuthorWithNoPostsDoesNothing() {
        when(postRepository.findIdsByAuthorId("u1")).thenReturn(List.of());

        postService.deleteAllByAuthorId("u1");

        verifyNoInteractions(postLikeRepository, commentRepository);
        verify(postRepository, never()).deleteById(anyString());
    }
}