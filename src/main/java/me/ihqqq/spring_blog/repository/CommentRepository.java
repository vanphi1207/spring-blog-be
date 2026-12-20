package me.ihqqq.spring_blog.repository;

import me.ihqqq.spring_blog.entity.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CommentRepository  extends JpaRepository<Comment, String> {

    @EntityGraph(attributePaths = {"author"})
    @Query("SELECT c FROM Comment c WHERE c.post.id = :postId AND c.parent IS NULL AND c.deleted = false ORDER BY c.createdAt ASC")
    Page<Comment> findTopLevelByPostId(@Param("postId") String postId, Pageable pageable);

    @EntityGraph(attributePaths = {"author"})
    @Query("SELECT c FROM Comment c WHERE c.parent.id = :parentId AND c.deleted = false ORDER BY c.createdAt ASC")
    List<Comment> findRepliesByParentId(@Param("parentId") String parentId);

    @EntityGraph(attributePaths = {"author"})
    @Query("""
            SELECT c FROM Comment c
            WHERE c.parent.id IN :parentIds
              AND c.deleted = false
            ORDER BY c.createdAt ASC
            """)
    List<Comment> findRepliesByParentIdIn(@Param("parentIds") List<String> parentIds);

    @Query("SELECT COUNT(c) FROM Comment c WHERE c.post.id = :postId AND c.deleted = false")
    long countByPostId(@Param("postId") String postId);

    Page<Comment> findByPostId(String postId, Pageable pageable);

    // Xóa reply trước (parent_id là FK tự trỏ), dùng khi xóa post
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Comment c WHERE c.post.id = :postId AND c.parent IS NOT NULL")
    void bulkDeleteRepliesByPostId(@Param("postId") String postId);

    // ---- Dùng khi xóa user ----

    // Id các comment gốc do user viết (để xóa reply của người khác bên dưới)
    @Query("SELECT c.id FROM Comment c WHERE c.author.id = :userId AND c.parent IS NULL")
    List<String> findTopLevelIdsByAuthorId(@Param("userId") String userId);

    // Bước 1: xóa mọi reply nằm dưới các comment gốc của user (kể cả reply của người khác)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Comment c WHERE c.parent.id IN :parentIds")
    void bulkDeleteRepliesByParentIds(@Param("parentIds") List<String> parentIds);

    // Bước 2: xóa các reply do user viết (nằm dưới comment của người khác)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Comment c WHERE c.author.id = :userId AND c.parent IS NOT NULL")
    void bulkDeleteRepliesByAuthorId(@Param("userId") String userId);

    // Bước 3: xóa các comment gốc còn lại của user (lúc này không còn reply nào trỏ vào)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Comment c WHERE c.author.id = :userId")
    void bulkDeleteByAuthorId(@Param("userId") String userId);

    // Sau đó xóa các comment còn lại của post
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Comment c WHERE c.post.id = :postId")
    void bulkDeleteByPostId(@Param("postId") String postId);

}