package me.ihqqq.spring_blog.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.repository.EmailVerificationTokenRepository;
import me.ihqqq.spring_blog.repository.PasswordResetTokenRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class UnverifiedUserCleanupService {

    UserRepository userRepository;
    EmailVerificationTokenRepository emailVerificationTokenRepository;
    PasswordResetTokenRepository passwordResetTokenRepository;

    @NonFinal
    @Value("${app.user.unverified-ttl:7d}")
    Duration unverifiedTtl;

    @Transactional
    public int deleteStaleUnverifiedUsers() {
        List<User> users = userRepository.findStaleUnverified(LocalDateTime.now().minus(unverifiedTtl));

        users.forEach(user -> {
            emailVerificationTokenRepository.deleteByUserId(user.getId());
            passwordResetTokenRepository.deleteByUserId(user.getId());
        });
        userRepository.deleteAll(users);

        log.info("Deleted {} unverified user(s)", users.size());
        return users.size();
    }
}