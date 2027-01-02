package me.ihqqq.spring_blog.service;

import lombok.RequiredArgsConstructor;
import me.ihqqq.spring_blog.constant.PostStatus;
import me.ihqqq.spring_blog.dto.response.AuthorProfileResponse;
import me.ihqqq.spring_blog.dto.response.PostSummaryResponse;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.PostRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trang tác giả công khai. "Tác giả" là người có ít nhất một bài đang đăng:
 * tài khoản chỉ đọc và tài khoản không tồn tại trả về cùng một lỗi.
 */
@Service
@RequiredArgsConstructor
public class AuthorService {

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final PostSummaryAssembler postSummaryAssembler;

    @Transactional(readOnly = true)
    public AuthorProfileResponse getProfile(String username) {
        User user = findUser(username);
        long postCount = postRepository.countByAuthorIdAndStatus(user.getId(), PostStatus.PUBLISHED);
        if (postCount == 0) {
            throw new AppException(ErrorCode.AUTHOR_NOT_FOUND);
        }

        return AuthorProfileResponse.builder()
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .avatarUrl(user.getAvatarUrl())
                .bio(user.getBio())
                .postCount(postCount)
                .build();
    }

    @Transactional(readOnly = true)
    public Page<PostSummaryResponse> getPosts(String username, Pageable pageable) {
        User user = findUser(username);
        if (postRepository.countByAuthorIdAndStatus(user.getId(), PostStatus.PUBLISHED) == 0) {
            throw new AppException(ErrorCode.AUTHOR_NOT_FOUND);
        }
        return postSummaryAssembler.toPage(
                postRepository.findByAuthorIdAndStatus(user.getId(), PostStatus.PUBLISHED, pageable));
    }

    private User findUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new AppException(ErrorCode.AUTHOR_NOT_FOUND));
    }
}
