package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.dto.response.PostSummaryResponse;
import me.ihqqq.spring_blog.entity.Category;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.entity.Tag;
import me.ihqqq.spring_blog.mapper.CategoryMapper;
import me.ihqqq.spring_blog.mapper.PostMapper;
import me.ihqqq.spring_blog.mapper.TagMapper;
import me.ihqqq.spring_blog.repository.CategoryRepository;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import me.ihqqq.spring_blog.repository.PostRepository;
import me.ihqqq.spring_blog.repository.TagRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostListLikeCountTest {

    @Mock PostRepository postRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock PostMapper postMapper;
    @Mock CategoryRepository categoryRepository;
    @Mock CategoryMapper categoryMapper;
    @Mock TagRepository tagRepository;
    @Mock TagMapper tagMapper;

    private final Pageable pageable = PageRequest.of(0, 10);
    private PostSummaryAssembler assembler;

    @BeforeEach
    void setUp() {
        assembler = new PostSummaryAssembler(postMapper, postLikeRepository);
        when(postMapper.toPostSummaryResponse(any(Post.class))).thenAnswer(invocation ->
                PostSummaryResponse.builder().id(((Post) invocation.getArgument(0)).getId()).build());
        // p1 có 3 like, p2 chưa có like nào nên không xuất hiện trong kết quả GROUP BY
        when(postLikeRepository.getLikeCountMap(List.of("p1", "p2"))).thenReturn(Map.of("p1", 3L));
    }

    private static Post post(String id) {
        Post post = new Post();
        post.setId(id);
        return post;
    }

    private Page<Post> twoPosts() {
        return new PageImpl<>(List.of(post("p1"), post("p2")), pageable, 2);
    }

    @Test
    void postsOfACategoryIncludeLikeCounts() {
        CategoryService service = new CategoryService(
                categoryRepository, postRepository, categoryMapper, assembler);
        when(categoryRepository.findBySlug("java")).thenReturn(Optional.of(new Category()));
        when(postRepository.findPublishedByCategorySlug("java", pageable)).thenReturn(twoPosts());

        assertThat(service.getPostsByCategory("java", pageable))
                .extracting(PostSummaryResponse::getLikeCount)
                .containsExactly(3L, 0L);
    }

    @Test
    void postsOfATagIncludeLikeCounts() {
        TagService service = new TagService(tagRepository, postRepository, tagMapper, assembler);
        when(tagRepository.findBySlug("spring")).thenReturn(Optional.of(new Tag()));
        when(postRepository.findPublishedByTagSlug("spring", pageable)).thenReturn(twoPosts());

        assertThat(service.getPostsByTag("spring", pageable))
                .extracting(PostSummaryResponse::getLikeCount)
                .containsExactly(3L, 0L);
    }
}