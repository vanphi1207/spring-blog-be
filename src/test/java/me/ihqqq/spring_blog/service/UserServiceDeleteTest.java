package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.CommentRepository;
import me.ihqqq.spring_blog.repository.EmailVerificationTokenRepository;
import me.ihqqq.spring_blog.repository.PasswordResetTokenRepository;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceDeleteTest {

    @Mock UserRepository userRepository;
    @Mock PostService postService;
    @Mock PostLikeRepository postLikeRepository;
    @Mock CommentRepository commentRepository;
    @Mock EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Mock PasswordResetTokenRepository passwordResetTokenRepository;

    @InjectMocks UserService userService;

    @BeforeEach
    void loginAsAdmin() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken("admin", "n/a"));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static User user(String id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        return user;
    }

    @Test
    void deletesDependentDataInForeignKeySafeOrder() {
        when(userRepository.findById("u2")).thenReturn(Optional.of(user("u2", "bob")));
        when(commentRepository.findTopLevelIdsByAuthorId("u2")).thenReturn(List.of("c1", "c2"));

        userService.deleteUserById("u2");

        InOrder order = inOrder(postService, postLikeRepository, commentRepository,
                emailVerificationTokenRepository, passwordResetTokenRepository, userRepository);
        order.verify(postService).deleteAllByAuthorId("u2");
        order.verify(postLikeRepository).deleteAllByUserId("u2");
        order.verify(commentRepository).bulkDeleteRepliesByParentIds(List.of("c1", "c2"));
        order.verify(commentRepository).bulkDeleteRepliesByAuthorId("u2");
        order.verify(commentRepository).bulkDeleteByAuthorId("u2");
        order.verify(emailVerificationTokenRepository).deleteByUserId("u2");
        order.verify(passwordResetTokenRepository).deleteByUserId("u2");
        order.verify(userRepository).deleteById("u2");
    }

    @Test
    void skipsReplyCleanupWhenUserHasNoTopLevelComments() {
        when(userRepository.findById("u2")).thenReturn(Optional.of(user("u2", "bob")));
        when(commentRepository.findTopLevelIdsByAuthorId("u2")).thenReturn(List.of());

        userService.deleteUserById("u2");

        verify(commentRepository, never()).bulkDeleteRepliesByParentIds(anyList());
        verify(commentRepository).bulkDeleteRepliesByAuthorId("u2");
        verify(commentRepository).bulkDeleteByAuthorId("u2");
        verify(userRepository).deleteById("u2");
    }

    @Test
    void adminCannotDeleteOwnAccount() {
        when(userRepository.findById("u1")).thenReturn(Optional.of(user("u1", "admin")));

        assertThat(errorCodeOf(() -> userService.deleteUserById("u1")))
                .isEqualTo(ErrorCode.CANNOT_DELETE_SELF);

        verifyNoInteractions(postService, postLikeRepository, commentRepository,
                emailVerificationTokenRepository, passwordResetTokenRepository);
        verify(userRepository, never()).deleteById(anyString());
    }

    @Test
    void deletingUnknownUserThrowsNotFound() {
        when(userRepository.findById("nope")).thenReturn(Optional.empty());

        assertThat(errorCodeOf(() -> userService.deleteUserById("nope")))
                .isEqualTo(ErrorCode.USER_NOT_FOUND);

        verifyNoInteractions(postService, postLikeRepository, commentRepository,
                emailVerificationTokenRepository, passwordResetTokenRepository);
    }
}