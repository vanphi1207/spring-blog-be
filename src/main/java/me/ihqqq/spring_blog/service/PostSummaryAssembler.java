package me.ihqqq.spring_blog.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import me.ihqqq.spring_blog.dto.response.PostSummaryResponse;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.mapper.PostMapper;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PostSummaryAssembler {

    PostMapper postMapper;
    PostLikeRepository postLikeRepository;

    public Page<PostSummaryResponse> toPage(Page<Post> posts) {
        Map<String, Long> likeCounts = likeCountsOf(posts.getContent());
        return posts.map(post -> toSummary(post, likeCounts));
    }

    public List<PostSummaryResponse> toList(List<Post> posts) {
        Map<String, Long> likeCounts = likeCountsOf(posts);
        return posts.stream().map(post -> toSummary(post, likeCounts)).toList();
    }

    private Map<String, Long> likeCountsOf(List<Post> posts) {
        return postLikeRepository.getLikeCountMap(posts.stream().map(Post::getId).toList());
    }

    private PostSummaryResponse toSummary(Post post, Map<String, Long> likeCounts) {
        PostSummaryResponse summary = postMapper.toPostSummaryResponse(post);
        summary.setLikeCount(likeCounts.getOrDefault(post.getId(), 0L));
        return summary;
    }
}