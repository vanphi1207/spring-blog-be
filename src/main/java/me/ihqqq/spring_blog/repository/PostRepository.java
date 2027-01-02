package me.ihqqq.spring_blog.repository;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.entity.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostRepository extends JpaRepository<Post, String> {

    @EntityGraph(attributePaths = {"author", "category"})
    Optional<Post> findBySlug(String slug);

    boolean existsBySlug(String slug);

    // Id tất cả bài của một tác giả (dùng khi xóa user)
    @Query("SELECT p.id FROM Post p WHERE p.author.id = :authorId")
    List<String> findIdsByAuthorId(@Param("authorId") String authorId);

    @Modifying
    @Query("UPDATE Post p SET p.viewCount = p.viewCount + 1 WHERE p.id = :postId")
    void incrementViewCount(@Param("postId") String postId);

    // Tác giả lấy bài của chính mình theo id (mọi status)
    @EntityGraph(attributePaths = {"author", "category"})
    Optional<Post> findByIdAndAuthorId(String id, String authorId);

    // List published posts (public)
    @EntityGraph(attributePaths = {"author", "category"})
    Page<Post> findByStatus(PostStatus status, Pageable pageable);

    long countByAuthorIdAndStatus(String authorId, PostStatus status);

    // List posts của một author
    @EntityGraph(attributePaths = {"author", "category"})
    Page<Post> findByAuthorId(String authorId, Pageable pageable);

    // Author xem posts của chính mình theo status
    @EntityGraph(attributePaths = {"author", "category"})
    Page<Post> findByAuthorIdAndStatus(String authorId, PostStatus status, Pageable pageable);

    // Filter theo category (chỉ published)
    @EntityGraph(attributePaths = {"author", "category"})
    Page<Post> findByStatusAndCategoryId(PostStatus status, String categoryId, Pageable pageable);

    // Filter theo category slug (chỉ published)
    @EntityGraph(attributePaths = {"author", "category"})
    @Query("SELECT p FROM Post p WHERE p.status = 'PUBLISHED' AND p.category.slug = :categorySlug")
    Page<Post> findPublishedByCategorySlug(@Param("categorySlug") String categorySlug, Pageable pageable);

    // Filter theo tag slug (chỉ published)
    @EntityGraph(attributePaths = {"author", "category"})
    @Query("SELECT p FROM Post p JOIN p.tags t WHERE p.status = 'PUBLISHED' AND t.slug = :tagSlug")
    Page<Post> findPublishedByTagSlug(@Param("tagSlug") String tagSlug, Pageable pageable);

    // Search theo title hoặc excerpt (chỉ published)
    @EntityGraph(attributePaths = {"author", "category"})
    @Query("SELECT p FROM Post p WHERE p.status = 'PUBLISHED' AND " +
            "(LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!' OR " +
            "LOWER(p.excerpt) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!')")
    Page<Post> searchPublished(@Param("keyword") String keyword, Pageable pageable);

    /**
     * Tìm related posts dựa trên category hoaặc tags chung
     * Loại trừ bài hiện tại, chỉ lấy PUBLISHED
     * Ưu tiên bài có nhiều tag chung nhất
     */
    @EntityGraph(attributePaths = {"author", "category"})
    @Query("""
            SELECT DISTINCT p FROM Post p
            LEFT JOIN p.tags t
            WHERE p.status = 'PUBLISHED'
              AND p.id <> :excludeId
              AND (
                  p.category.id = :categoryId
                  OR t.id IN :tagIds
              )
            ORDER BY p.publishedAt DESC
            """)
    List<Post> findRelatedPosts(
            @Param("excludeId") String excludeId,
            @Param("categoryId") String categoryId,
            @Param("tagIds") List<String> tagIds,
            Pageable pageable);

    /**
     * Fallback: lấy bài mới nhất khi không có related posts
     */
    @EntityGraph(attributePaths = {"author", "category"})
    @Query("SELECT p FROM Post p WHERE p.status = 'PUBLISHED' AND p.id <> :excludeId ORDER BY p.publishedAt DESC")
    List<Post> findLatestExcluding(@Param("excludeId") String excludeId, Pageable pageable);

}