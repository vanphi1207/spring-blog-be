package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.dto.response.CommentResponse;
import me.ihqqq.spring_blog.entity.Comment;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.mapper.CommentMapper;
import me.ihqqq.spring_blog.repository.CommentRepository;
import me.ihqqq.spring_blog.repository.PostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceListTest {

    private static final Pageable PAGE = PageRequest.of(0, 10);

    @Mock CommentRepository commentRepository;
    @Mock PostRepository postRepository;
    @Mock CommentMapper commentMapper;

    @InjectMocks CommentService commentService;

    @BeforeEach
    void publishedPostAndSimpleMapper() {
        Post post = new Post();
        post.setId("p1");
        post.setStatus(PostStatus.PUBLISHED);
        when(postRepository.findById("p1")).thenReturn(Optional.of(post));

        // lenient: test "trang rỗng" không gọi mapper
        org.mockito.Mockito.lenient().when(commentMapper.toCommentResponse(any(Comment.class)))
                .thenAnswer(invocation -> {
                    Comment c = invocation.getArgument(0);
                    return CommentResponse.builder()
                            .id(c.getId())
                            .content(c.getContent())
                            .deleted(c.isDeleted())
                            .build();
                });
    }

    private static Comment comment(String id, Comment parent) {
        Comment c = new Comment();
        c.setId(id);
        c.setContent("content-" + id);
        c.setParent(parent);
        return c;
    }

    @Test
    void loadsRepliesOfTheWholePageWithOneQueryAndGroupsThemByParent() {
        Comment t1 = comment("t1", null);
        Comment t2 = comment("t2", null);
        Comment r1 = comment("r1", t1);
        Comment r2 = comment("r2", t2);
        Comment r3 = comment("r3", t1);
        Page<Comment> page = new PageImpl<>(List.of(t1, t2), PAGE, 2);
        when(commentRepository.findTopLevelByPostId(eq("p1"), any(Pageable.class))).thenReturn(page);
        when(commentRepository.findRepliesByParentIdIn(List.of("t1", "t2"))).thenReturn(List.of(r1, r2, r3));

        Page<CommentResponse> result = commentService.getCommentsByPost("p1", PAGE);

        assertThat(result.getContent()).extracting(CommentResponse::getId).containsExactly("t1", "t2");
        assertThat(result.getContent().get(0).getReplies())
                .extracting(CommentResponse::getId).containsExactly("r1", "r3");
        assertThat(result.getContent().get(1).getReplies())
                .extracting(CommentResponse::getId).containsExactly("r2");

        verify(commentRepository, times(1)).findRepliesByParentIdIn(anyList());
        verify(commentRepository, never()).findRepliesByParentId(anyString());
    }

    @Test
    void commentWithoutRepliesGetsAnEmptyList() {
        Comment t1 = comment("t1", null);
        when(commentRepository.findTopLevelByPostId(eq("p1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(t1), PAGE, 1));
        when(commentRepository.findRepliesByParentIdIn(List.of("t1"))).thenReturn(List.of());

        Page<CommentResponse> result = commentService.getCommentsByPost("p1", PAGE);

        assertThat(result.getContent().get(0).getReplies()).isEmpty();
    }

    @Test
    void emptyPageDoesNotQueryForReplies() {
        when(commentRepository.findTopLevelByPostId(eq("p1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PAGE, 0));

        Page<CommentResponse> result = commentService.getCommentsByPost("p1", PAGE);

        assertThat(result.getContent()).isEmpty();
        verify(commentRepository, never()).findRepliesByParentIdIn(anyList());
    }

    @Test
    void deletedRepliesHaveTheirContentHidden() {
        Comment t1 = comment("t1", null);
        Comment r1 = comment("r1", t1);
        r1.setDeleted(true);
        when(commentRepository.findTopLevelByPostId(eq("p1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(t1), PAGE, 1));
        when(commentRepository.findRepliesByParentIdIn(List.of("t1"))).thenReturn(List.of(r1));

        Page<CommentResponse> result = commentService.getCommentsByPost("p1", PAGE);

        assertThat(result.getContent().get(0).getReplies().get(0).getContent())
                .isEqualTo("[Bình luận đã bị xoá]");
    }
}