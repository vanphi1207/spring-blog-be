package me.ihqqq.spring_blog.repository;

import me.ihqqq.spring_blog.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByUsername(String username);
    boolean existsByEmail(String email);
    Optional<User> findByEmail(String email);

    // Chỉ lấy một cột (không load cả user) vì được gọi cho mỗi request có token. Rỗng nếu chưa từng đổi mật khẩu
    @Query("SELECT u.passwordChangedAt FROM User u WHERE u.username = :username")
    Optional<LocalDateTime> findPasswordChangedAtByUsername(@Param("username") String username);
}