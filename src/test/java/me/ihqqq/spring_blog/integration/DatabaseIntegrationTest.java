package me.ihqqq.spring_blog.integration;

import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.entity.*;
import me.ihqqq.spring_blog.repository.*;
import me.ihqqq.spring_blog.util.LikeUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDateTime;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Chạy với MySQL thật (cần Docker). Flyway dựng schema từ đầu rồi Hibernate "validate",
 * nên chỉ cần context khởi động được là migration đã khớp với entity.
 */
@Testcontainers
@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "DB_URL=unused", "DB_USERNAME=unused", "DB_PASSWORD=unused",
        "MAIL_HOST=localhost", "MAIL_PORT=1025", "MAIL_USERNAME=test", "MAIL_PASSWORD=test",
        "MAIL_FROM=test@example.com",
        "JWT_SIGNER_KEY=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
        "CLOUDINARY_CLOUD_NAME=test", "CLOUDINARY_API_KEY=test", "CLOUDINARY_API_SECRET=test",
        "ADMIN_PASSWORD=Tc-Local-Only-9f3kQz"
})
@Transactional // mỗi test được rollback
class DatabaseIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired UserRepository userRepository;
    @Autowired PostRepository postRepository;
    @Autowired CommentRepository commentRepository;
    @Autowired TagRepository tagRepository;
    @Autowired InvalidatedTokenRepository invalidatedTokenRepository;

    private User saveUser(String username) {
        return userRepository.saveAndFlush(User.builder()
                .username(username)
                .email(username + "@example.com")
                .password("hash")
                .build());
    }

    private Post savePost(User author, String title, String slug) {
        return postRepository.saveAndFlush(Post.builder()
                .title(title)
                .slug(slug)
                .content("content")
                .status(PostStatus.PUBLISHED)
                .author(author)
                .build());
    }

    private Tag saveTag(String name, String slug) {
        return tagRepository.saveAndFlush(Tag.builder().name(name).slug(slug).build());
    }

    @Test
    void tagNamesDifferingOnlyByAccentAreDistinct() {
        saveTag("má", "ma");
        saveTag("ma", "ma-1");

        assertThat(tagRepository.findByNameIgnoreCase("ma")).map(Tag::getSlug).contains("ma-1");
    }

    @Test
    void tagNamesDifferingOnlyByCaseStillConflict() {
        saveTag("java", "java");

        assertThatThrownBy(() -> saveTag("Java", "java-1"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void searchTreatsPercentLiterally() {
        User author = saveUser("writer");
        savePost(author, "Giảm 50% học phí", "giam-50");
        savePost(author, "Bài bình thường", "binh-thuong");

        var result = postRepository.searchPublished(LikeUtils.escape("%"), PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(Post::getSlug).containsExactly("giam-50");
    }

    @Test
    void commentsFollowTheRequestedSort() throws InterruptedException {
        User author = saveUser("writer");
        Post post = savePost(author, "Bài", "bai");
        for (String content : new String[]{"cũ", "mới"}) {
            commentRepository.saveAndFlush(Comment.builder()
                    .content(content).post(post).author(author).build());
            Thread.sleep(10);
        }

        var newestFirst = commentRepository.findTopLevelByPostId(post.getId(),
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(newestFirst.getContent()).extracting(Comment::getContent).containsExactly("mới", "cũ");
    }

    @Test
    void staleUnverifiedQuerySkipsUsersWithContent() {
        User idle = saveUser("idle");
        User writer = saveUser("writer");
        savePost(writer, "Bài", "bai");

        var stale = userRepository.findStaleUnverified(LocalDateTime.now().plusDays(1));

        assertThat(stale).extracting(User::getId).containsExactly(idle.getId());
    }

    // Không dùng transaction chung: cần INSERT đầu tiên commit thật
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void sameTokenCannotBeInvalidatedTwice() {
        Date expiry = new Date(System.currentTimeMillis() + 60_000);
        invalidatedTokenRepository.saveAndFlush(
                InvalidatedToken.builder().id("jti-1").expiryTime(expiry).build());

        assertThatThrownBy(() -> invalidatedTokenRepository.saveAndFlush(
                InvalidatedToken.builder().id("jti-1").expiryTime(expiry).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}