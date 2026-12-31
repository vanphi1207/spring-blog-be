package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.dto.request.PostRequest;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.mapper.PostMapper;
import me.ihqqq.spring_blog.repository.PostRepository;
import me.ihqqq.spring_blog.repository.TagRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import me.ihqqq.spring_blog.validator.CloudinaryUrlValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceTagTest {

    @Mock PostRepository postRepository;
    @Mock UserRepository userRepository;
    @Mock TagRepository tagRepository;
    @Mock PostMapper postMapper;
    @Mock CloudinaryUrlValidator cloudinaryUrlValidator;

    @InjectMocks PostService postService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void unknownTagIdIsRejectedAndNothingIsSaved() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));
        PostRequest request = PostRequest.builder()
                .title("Hello").content("World").tagIds(Set.of("missing")).build();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(new User()));
        when(postMapper.toPost(request)).thenReturn(new Post());
        when(tagRepository.findAllById(Set.of("missing"))).thenReturn(List.of());

        assertThatThrownBy(() -> postService.createPost(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TAG_NOT_FOUND);
        verify(postRepository, never()).save(any());
    }
}