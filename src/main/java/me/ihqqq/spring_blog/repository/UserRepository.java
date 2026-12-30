package me.ihqqq.spring_blog.repository;

import jakarta.persistence.LockModeType;
import me.ihqqq.spring_blog.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByUsername(String username);
    boolean existsByEmail(String email);
    Optional<User> findByEmail(String email);

    @Query("""
            SELECT new me.ihqqq.spring_blog.repository.SessionState(u.createdAt, u.passwordChangedAt, u.rolesChangedAt)
            FROM User u WHERE u.username = :username
            """)
    Optional<SessionState> findSessionStateByUsername(@Param("username") String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT u FROM User u
            WHERE u.emailVerified = false
              AND u.createdAt < :cutoff
              AND NOT EXISTS (SELECT p.id FROM Post p WHERE p.author = u)
              AND NOT EXISTS (SELECT c.id FROM Comment c WHERE c.author = u)
              AND NOT EXISTS (SELECT l.id FROM PostLike l WHERE l.user = u)
            """)
    List<User> findStaleUnverified(@Param("cutoff") LocalDateTime cutoff);
}