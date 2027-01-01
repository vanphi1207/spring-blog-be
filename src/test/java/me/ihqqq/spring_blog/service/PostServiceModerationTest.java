package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.dto.request.PostRequest;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.ErrorCode;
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

import java.util.List;
import java.util.Optional;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceModerationTest {

    @Mock PostRepository postRepository;
    @Mock CloudinaryUrlValidator cloudinaryUrlValidator;

    @InjectMocks PostService postService;

    private Post post;

    @BeforeEach
    void hiddenPostOwnedByCurrentUser() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));
        User author = new User();
        author.setUsername("alice");
        post = Post.builder().title("Title").slug("title").content("content")
                .status(PostStatus.HIDDEN).author(author).build();
        when(postRepository.findById("p1")).thenReturn(Optional.of(post));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authorCannotPublishAHiddenPost() {
        assertThat(errorCodeOf(() -> postService.publishPost("p1"))).isEqualTo(ErrorCode.POST_HIDDEN);
        assertThat(post.getStatus()).isEqualTo(PostStatus.HIDDEN);
    }

    @Test
    void authorCannotEscapeThroughUnpublish() {
        assertThat(errorCodeOf(() -> postService.unpublishPost("p1"))).isEqualTo(ErrorCode.POST_HIDDEN);
        assertThat(post.getStatus()).isEqualTo(PostStatus.HIDDEN);
    }

    @Test
    void authorCannotChangeTheStatusThroughUpdate() {
        PostRequest request = PostRequest.builder()
                .title("Title").content("content").status(PostStatus.PUBLISHED).build();

        assertThat(errorCodeOf(() -> postService.updatePost("p1", request))).isEqualTo(ErrorCode.POST_HIDDEN);
        assertThat(post.getStatus()).isEqualTo(PostStatus.HIDDEN);
    }
}
