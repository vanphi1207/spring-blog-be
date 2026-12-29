package me.ihqqq.spring_blog.repository;

import me.ihqqq.spring_blog.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
}