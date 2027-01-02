package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.PostRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthorServiceTest {

    @Mock UserRepository userRepository;
    @Mock PostRepository postRepository;
    @Mock PostSummaryAssembler postSummaryAssembler;

    @InjectMocks AuthorService service;

    private void existingUser(long publishedPosts) {
        User user = new User();
        user.setId("u1");
        user.setUsername("alice");
        user.setBio("Hello");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(postRepository.countByAuthorIdAndStatus("u1", PostStatus.PUBLISHED)).thenReturn(publishedPosts);
    }

    @Test
    void authorWithPublishedPostsHasAPublicProfile() {
        existingUser(2);

        var profile = service.getProfile("alice");

        assertThat(profile.getUsername()).isEqualTo("alice");
        assertThat(profile.getBio()).isEqualTo("Hello");
        assertThat(profile.getPostCount()).isEqualTo(2);
    }

    @Test
    void readerWithoutPublishedPostsIsNotExposed() {
        existingUser(0);

        assertThat(errorCodeOf(() -> service.getProfile("alice"))).isEqualTo(ErrorCode.AUTHOR_NOT_FOUND);
    }

    @Test
    void unknownUsernameGivesTheSameError() {
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThat(errorCodeOf(() -> service.getProfile("nobody"))).isEqualTo(ErrorCode.AUTHOR_NOT_FOUND);
    }
}
