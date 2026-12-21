package me.ihqqq.spring_blog.service;

import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import me.ihqqq.spring_blog.constant.PredefinedRole;
import me.ihqqq.spring_blog.dto.request.UserCreationRequest;
import me.ihqqq.spring_blog.dto.request.UserProfileUpdateRequest;
import me.ihqqq.spring_blog.dto.request.UserRoleUpdateRequest;
import me.ihqqq.spring_blog.dto.request.UserUpdateRequest;
import me.ihqqq.spring_blog.dto.response.UserResponse;
import me.ihqqq.spring_blog.entity.Role;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.mapper.UserMapper;
import me.ihqqq.spring_blog.repository.CommentRepository;
import me.ihqqq.spring_blog.repository.EmailVerificationTokenRepository;
import me.ihqqq.spring_blog.repository.PasswordResetTokenRepository;
import me.ihqqq.spring_blog.repository.PostLikeRepository;
import me.ihqqq.spring_blog.repository.RoleRepository;
import me.ihqqq.spring_blog.validator.CloudinaryUrlValidator;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserService {

    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;
    RoleRepository roleRepository;
    EmailVerificationService emailVerificationService;
    PostService postService;
    CloudinaryUrlValidator cloudinaryUrlValidator;
    PostLikeRepository postLikeRepository;
    CommentRepository commentRepository;
    EmailVerificationTokenRepository emailVerificationTokenRepository;
    PasswordResetTokenRepository passwordResetTokenRepository;

    /**
     * Đăng ký tài khoản mới -> gửi email xác thực
     */
    @Transactional
    public UserResponse createUser(UserCreationRequest request) {
        if(userRepository.existsByEmail(request.getEmail())) {
            throw new AppException(ErrorCode.USER_EXISTED);
        }

        User user = userMapper.toUser(request);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setEmailVerified(false);

        HashSet<Role> roles = new HashSet<>();
        roleRepository.findById(PredefinedRole.USER_ROLE).ifPresent(roles::add);
        user.setRoles(roles);

        try {
            user = userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            throw new AppException(ErrorCode.USER_EXISTED);
        }

        emailVerificationService.sendVerificationEmail(user);

        return userMapper.toUserResponse(user);
    }

    @PostAuthorize("returnObject.username == authentication.name")
    public UserResponse updateUser(String id, UserUpdateRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        String currentUser = SecurityContextHolder.getContext().getAuthentication().getName();
        if(!user.getUsername().equals(currentUser)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        // Đổi mật khẩu phải xác nhận mật khẩu hiện tại (chặn người cầm được token đổi mật khẩu luôn)
        boolean changingPassword = request.getPassword() != null;
        if (changingPassword
                && (request.getCurrentPassword() == null
                || !passwordEncoder.matches(request.getCurrentPassword(), user.getPassword()))) {
            throw new AppException(ErrorCode.INVALID_CURRENT_PASSWORD);
        }

        userMapper.updateUser(user, request);

        if (changingPassword) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        return userMapper.toUserResponse(userRepository.save(user));
    }

    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateUserRoles(String id, UserRoleUpdateRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        var roles = roleRepository.findAllById(request.getRoles());
        user.setRoles(new HashSet<>(roles));
        return userMapper.toUserResponse(userRepository.save(user));
    }

    //Chỉ cập nhật bio, avatarUrl chỉ được set qua updateAvatarUrl()
    public UserResponse updateMyProfile(UserProfileUpdateRequest request) {
        var context = SecurityContextHolder.getContext();
        String username = context.getAuthentication().getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        if(request.getBio() != null) {
            user.setBio(request.getBio());
        }

        return userMapper.toUserResponse(userRepository.save(user));
    }

    public UserResponse updateAvatarUrl(String avatarUrl) {
        cloudinaryUrlValidator.validateAvatar(avatarUrl);

        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        user.setAvatarUrl(avatarUrl);
        return userMapper.toUserResponse(userRepository.save(user));
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Page<UserResponse> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(userMapper::toUserResponse);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse getUserById(String id) {
        return userMapper.toUserResponse(userRepository.findById(id).orElseThrow(() ->
                new AppException(ErrorCode.USER_NOT_FOUND)));
    }

    /**
     * Xóa hẳn user cùng toàn bộ dữ liệu liên quan.
     * Thứ tự xóa quan trọng vì các khóa ngoại trỏ về user/comment/post:
     * bài viết của user -> like của user -> comment (reply trước, gốc sau) -> token email -> user.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteUserById(String id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        if (user.getUsername().equals(currentUsername)) {
            throw new AppException(ErrorCode.CANNOT_DELETE_SELF);
        }

        // 1. Bài viết của user (kèm comment và like của từng bài)
        postService.deleteAllByAuthorId(id);

        // 2. Like của user trên bài của người khác
        postLikeRepository.deleteAllByUserId(id);

        // 3. Comment của user
        List<String> topLevelIds = commentRepository.findTopLevelIdsByAuthorId(id);
        if (!topLevelIds.isEmpty()) {
            commentRepository.bulkDeleteRepliesByParentIds(topLevelIds);
        }
        commentRepository.bulkDeleteRepliesByAuthorId(id);
        commentRepository.bulkDeleteByAuthorId(id);

        // 4. Token xác thực email và token đặt lại mật khẩu còn sót
        emailVerificationTokenRepository.deleteByUserId(id);
        passwordResetTokenRepository.deleteByUserId(id);

        // 5. Cuối cùng xóa user (Hibernate tự dọn bảng nối user_roles)
        userRepository.deleteById(id);
    }

    public UserResponse getMyInfo() {
        var context = SecurityContextHolder.getContext();
        String name = context.getAuthentication().getName();

        User user = userRepository.findByUsername(name).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        return userMapper.toUserResponse(user);
    }


}