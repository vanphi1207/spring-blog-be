package me.ihqqq.spring_blog.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.util.LikeUtils;
import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.dto.request.PostRequest;
import me.ihqqq.spring_blog.dto.response.PostResponse;
import me.ihqqq.spring_blog.dto.response.PostSummaryResponse;
import me.ihqqq.spring_blog.entity.Category;
import me.ihqqq.spring_blog.entity.Post;
import me.ihqqq.spring_blog.entity.Tag;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.mapper.PostMapper;
import me.ihqqq.spring_blog.repository.CategoryRepository;
import me.ihqqq.spring_blog.repository.CommentRepository;
import me.ihqqq.spring_blog.validator.CloudinaryUrlValidator;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import me.ihqqq.spring_blog.repository.PostRepository;
import me.ihqqq.spring_blog.repository.TagRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import me.ihqqq.spring_blog.util.ReadingTimeUtils;
import me.ihqqq.spring_blog.util.SlugUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class PostService {

    private static final Set<String> RESERVED_SLUGS = Set.of("search");

    PostRepository postRepository;
    UserRepository userRepository;
    CategoryRepository categoryRepository;
    TagRepository tagRepository;
    PostLikeRepository postLikeRepository;
    CommentRepository commentRepository;
    CloudinaryUrlValidator cloudinaryUrlValidator;
    PostMapper postMapper;
    PostSummaryAssembler postSummaryAssembler;


    @Transactional(readOnly = true)
    public Page<PostSummaryResponse> getPublishedPosts(Pageable pageable) {
        Page<Post> posts = postRepository.findByStatus(PostStatus.PUBLISHED, pageable);
        return postSummaryAssembler.toPage(posts);
    }

    @Transactional
    public PostResponse getPostBySlug(String slug) {
        Post post = postRepository.findBySlug(slug)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));

        if (post.getStatus() != PostStatus.PUBLISHED) {
            throw new AppException(ErrorCode.POST_NOT_FOUND);
        }

        postRepository.incrementViewCount(post.getId());

        PostResponse response = postMapper.toPostResponse(post);
        response.setViewCount(response.getViewCount() + 1);

        return enrichResponse(response, post.getId());
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryResponse> searchPosts(String keyword, Pageable pageable) {
        if (keyword == null || keyword.isBlank()) {
            return getPublishedPosts(pageable);
        }
        Page<Post> posts = postRepository.searchPublished(LikeUtils.escape(keyword.trim()), pageable);
        return postSummaryAssembler.toPage(posts);
    }


    @Transactional(readOnly = true)
    public List<PostSummaryResponse> getRelatedPosts(String postId, int limit) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));

        if (post.getStatus() != PostStatus.PUBLISHED) {
            throw new AppException(ErrorCode.POST_NOT_FOUND);
        }

        String categoryId = post.getCategory() != null ? post.getCategory().getId() : null;
        List<String> tagIds = post.getTags().stream().map(Tag::getId).toList();

        List<Post> related;

        if (categoryId != null || !tagIds.isEmpty()) {
            related = postRepository.findRelatedPosts(
                    postId,
                    categoryId != null ? categoryId : "NONE",
                    tagIds.isEmpty() ? List.of("NONE") : tagIds,
                    PageRequest.of(0, limit)
            );
        } else {
            related = Collections.emptyList();
        }

        if (related.size() < limit) {
            List<Post> latest = postRepository.findLatestExcluding(postId, PageRequest.of(0, limit));
            Set<String> existingIds = new HashSet<>();
            related.forEach(p -> existingIds.add(p.getId()));

            List<Post> mutableRelated = new java.util.ArrayList<>(related);
            for (Post p : latest) {
                if (mutableRelated.size() >= limit) break;
                if (!existingIds.contains(p.getId())) {
                    mutableRelated.add(p);
                    existingIds.add(p.getId());
                }
            }
            related = mutableRelated;
        }

        return postSummaryAssembler.toList(related);
    }


    @PreAuthorize("hasAnyRole('AUTHOR', 'ADMIN')")
    @Transactional
    public PostResponse createPost(PostRequest request) {
        rejectHiddenRequest(request.getStatus());
        cloudinaryUrlValidator.validateThumbnail(request.getThumbnailUrl());

        User author = getCurrentUser();
        String slug = generateUniqueSlug(request.getTitle());

        Post post = postMapper.toPost(request);
        post.setSlug(slug);
        post.setAuthor(author);
        post.setStatus(request.getStatus() != null ? request.getStatus() : PostStatus.DRAFT);
        post.setReadingTime(ReadingTimeUtils.calculate(request.getContent()));
        recordFirstPublication(post);

        if (request.getCategoryId() != null) {
            Category category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));
            post.setCategory(category);
        }

        if (request.getTagIds() != null && !request.getTagIds().isEmpty()) {
            post.setTags(resolveTags(request.getTagIds()));
        }

        Post saved = postRepository.save(post);
        return enrichResponse(postMapper.toPostResponse(saved), saved.getId());
    }

    @PreAuthorize("hasAnyRole('AUTHOR', 'ADMIN')")
    @Transactional
    public PostResponse updatePost(String id, PostRequest request) {
        cloudinaryUrlValidator.validateThumbnail(request.getThumbnailUrl());

        Post post = getPostAndCheckOwnership(id);
        rejectHiddenRequest(request.getStatus());
        // Bài bị ẩn vẫn sửa được nội dung (để khắc phục) nhưng không đổi được trạng thái
        if (request.getStatus() != null) {
            requireNotHidden(post);
        }

        // Bài đã từng đăng thì giữ nguyên URL để link đã chia sẻ không chết.
        // Bài chưa từng đăng chỉ đổi URL khi slug thực sự khác (đổi hoa/thường hay dấu câu thì giữ nguyên)
        boolean everPublished = post.getPublishedAt() != null || post.getStatus() == PostStatus.PUBLISHED;
        if (!everPublished && !SlugUtils.toSlug(post.getTitle()).equals(SlugUtils.toSlug(request.getTitle()))) {
            post.setSlug(generateUniqueSlug(request.getTitle()));
        }

        postMapper.updatePost(post, request);
        post.setReadingTime(ReadingTimeUtils.calculate(request.getContent()));

        if (request.getStatus() != null) {
            post.setStatus(request.getStatus());
        }
        recordFirstPublication(post);

        if (request.getCategoryId() != null) {
            Category category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));
            post.setCategory(category);
        } else {
            post.setCategory(null);
        }

        if (request.getTagIds() != null) {
            post.setTags(resolveTags(request.getTagIds()));
        } else {
            post.getTags().clear();
        }

        Post saved = postRepository.save(post);
        return enrichResponse(postMapper.toPostResponse(saved), saved.getId());
    }

    @Transactional
    public void deletedPost(String id) {
        Post post = getPostAndCheckOwnership(id);
        deletePostWithRelations(post.getId());
    }

    @PreAuthorize("hasAnyRole('AUTHOR', 'ADMIN')")
    @Transactional
    public PostResponse publishPost(String id) {
        Post post = getPostAndCheckOwnership(id);
        requireNotHidden(post);
        post.setStatus(PostStatus.PUBLISHED);
        recordFirstPublication(post);
        Post saved = postRepository.save(post);
        return enrichResponse(postMapper.toPostResponse(saved), saved.getId());
    }

    @Transactional
    public PostResponse unpublishPost(String id) {
        Post post = getPostAndCheckOwnership(id);
        requireNotHidden(post);
        post.setStatus(PostStatus.DRAFT);
        Post saved = postRepository.save(post);
        return enrichResponse(postMapper.toPostResponse(saved), saved.getId());
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryResponse> getMyPosts(PostStatus status, Pageable pageable) {
        User author = getCurrentUser();

        Page<Post> posts = (status != null)
                ? postRepository.findByAuthorIdAndStatus(author.getId(), status, pageable)
                : postRepository.findByAuthorId(author.getId(), pageable);

        return postSummaryAssembler.toPage(posts);
    }


    // Tác giả xem chi tiết bài của mình (kể cả DRAFT) để chỉnh sửa; không tăng viewCount
    @Transactional(readOnly = true)
    public PostResponse getMyPost(String id) {
        User author = getCurrentUser();

        // Không phải bài của mình -> trả 404 như không tồn tại, tránh lộ sự tồn tại của bài người khác
        Post post = postRepository.findByIdAndAuthorId(id, author.getId())
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));

        return enrichResponse(postMapper.toPostResponse(post), post.getId());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<PostSummaryResponse> getAllPosts(Pageable pageable) {
        Page<Post> posts = postRepository.findAll(pageable);
        return postSummaryAssembler.toPage(posts);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void adminDeletedPost(String id) {
        if (!postRepository.existsById(id)) {
            throw new AppException(ErrorCode.POST_NOT_FOUND);
        }
        deletePostWithRelations(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public PostResponse adminGetPost(String id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
        return enrichResponse(postMapper.toPostResponse(post), post.getId());
    }


    /**
     * Xóa toàn bộ bài viết của một tác giả (kèm comment, like của từng bài).
     * Chỉ dùng nội bộ khi xóa user; việc kiểm tra quyền do nơi gọi đảm nhiệm.
     */
    @Transactional
    public void deleteAllByAuthorId(String authorId) {
        postRepository.findIdsByAuthorId(authorId).forEach(this::deletePostWithRelations);
    }

    // Thứ tự quan trọng: like -> reply -> comment gốc -> post (tránh vi phạm FK)
    private void deletePostWithRelations(String postId) {
        postLikeRepository.deleteAllByPostId(postId);
        commentRepository.bulkDeleteRepliesByPostId(postId);
        commentRepository.bulkDeleteByPostId(postId);
        postRepository.deleteById(postId);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public PostResponse adminHidePost(String id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
        post.setStatus(PostStatus.HIDDEN);
        log.warn("Post hidden by admin: {}", id);
        return enrichResponse(postMapper.toPostResponse(postRepository.save(post)), id);
    }

    // Bỏ ẩn thì bài về bản nháp, tác giả tự quyết định đăng lại
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public PostResponse adminUnhidePost(String id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
        if (post.getStatus() != PostStatus.HIDDEN) {
            throw new AppException(ErrorCode.INVALID_POST_STATUS);
        }
        post.setStatus(PostStatus.DRAFT);
        log.info("Post unhidden by admin: {}", id);
        return enrichResponse(postMapper.toPostResponse(postRepository.save(post)), id);
    }

    private static void rejectHiddenRequest(PostStatus requested) {
        if (requested == PostStatus.HIDDEN) {
            throw new AppException(ErrorCode.INVALID_POST_STATUS);
        }
    }

    private static void requireNotHidden(Post post) {
        if (post.getStatus() == PostStatus.HIDDEN) {
            throw new AppException(ErrorCode.POST_HIDDEN);
        }
    }

    private void recordFirstPublication(Post post) {
        if (post.getStatus() == PostStatus.PUBLISHED && post.getPublishedAt() == null) {
            post.setPublishedAt(LocalDateTime.now());
        }
    }

    private PostResponse enrichResponse(PostResponse response, String postId) {
        response.setLikeCount(postLikeRepository.countByPostId(postId));
        return response;
    }

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }

    private Post getPostAndCheckOwnership(String id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));

        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        boolean isAdmin = SecurityContextHolder.getContext()
                .getAuthentication().getAuthorities()
                .stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin && !post.getAuthor().getUsername().equals(currentUsername)) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }

        return post;
    }

    private Set<Tag> resolveTags(Set<String> tagIds) {
        if (tagIds.size() > 10) {
            throw new AppException(ErrorCode.TAG_LIMIT_EXCEEDED);
        }
        // findAllById ném lỗi 500 nếu có phần tử null, và lặng lẽ bỏ qua id không tồn tại
        if (tagIds.stream().anyMatch(Objects::isNull)) {
            throw new AppException(ErrorCode.TAG_NOT_FOUND);
        }
        Set<Tag> tags = new HashSet<>(tagRepository.findAllById(tagIds));
        if (tags.size() != tagIds.size()) {
            throw new AppException(ErrorCode.TAG_NOT_FOUND);
        }
        return tags;
    }

    private String generateUniqueSlug(String title) {
        return SlugUtils.toUniqueSlug(title, "post",
                slug -> RESERVED_SLUGS.contains(slug) || postRepository.existsBySlug(slug));
    }
}