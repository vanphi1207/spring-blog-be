package me.ihqqq.spring_blog.service;

import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import me.ihqqq.spring_blog.constant.PredefinedRole;
import com.nimbusds.jose.JOSEException;
import me.ihqqq.spring_blog.dto.request.ChangePasswordRequest;
import me.ihqqq.spring_blog.dto.request.UserCreationRequest;
import me.ihqqq.spring_blog.dto.request.UserProfileUpdateRequest;
import me.ihqqq.spring_blog.dto.request.UserRoleUpdateRequest;
import me.ihqqq.spring_blog.dto.request.UserUpdateRequest;
import me.ihqqq.spring_blog.dto.response.AuthenticationResponse;
import me.ihqqq.spring_blog.dto.response.UserResponse;
import me.ihqqq.spring_blog.entity.Role;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.util.AfterCommit;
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

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserService {

    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;
    EmailService emailService;
    AuthenticationService authenticationService;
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
            // saveAndFlush: chạy INSERT ngay để lỗi trùng username/email bị bắt tại đây, không phải lúc commit
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new AppException(ErrorCode.USER_EXISTED);
        }

        emailVerificationService.sendVerificationEmail(user);

        return userMapper.toUserResponse(user);
    }

    @PostAuthorize("returnObject.username == authentication.name")
    public UserResponse updateUser(String id, UserUpdateRequest request) {
        // Đổi mật khẩu đã chuyển sang changeMyPassword (đá phiên cũ và cấp token mới).
        // Từ chối rõ ràng thay vì lặng lẽ bỏ qua để client cũ không tưởng đã đổi được mật khẩu.
        if (request.getPassword() != null || request.getCurrentPassword() != null) {
            throw new AppException(ErrorCode.USE_CHANGE_PASSWORD_ENDPOINT);
        }

        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        String currentUser = SecurityContextHolder.getContext().getAuthentication().getName();
        if(!user.getUsername().equals(currentUser)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        userMapper.updateUser(user, request);

        return userMapper.toUserResponse(userRepository.save(user));
    }

    /**
     * Đổi mật khẩu của chính mình. Mọi phiên đăng nhập cũ (kể cả của kẻ đang giữ token bị đánh cắp) bị đá ra;
     * phiên hiện tại nhận ngay một token mới nên người dùng không phải đăng nhập lại.
     */
    @Transactional
    public AuthenticationResponse changeMyPassword(ChangePasswordRequest request) throws JOSEException {
        String name = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByUsername(name)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        // Phải xác nhận mật khẩu hiện tại (chặn người cầm được token đổi mật khẩu luôn)
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new AppException(ErrorCode.INVALID_CURRENT_PASSWORD);
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        // Mọi token phát hành trước thời điểm này (kể cả refresh token) bị từ chối
        user.setPasswordChangedAt(LocalDateTime.now());
        userRepository.save(user);
        // Link đặt lại mật khẩu đã gửi trước đó không được dùng nữa
        passwordResetTokenRepository.deleteByUserId(user.getId());

        // Báo cho chủ tài khoản biết, phòng trường hợp người khác đổi mật khẩu bằng phiên bị đánh cắp
        AfterCommit.run(() -> emailService.sendPasswordChangedEmail(user.getEmail(), user.getUsername()));

        return authenticationService.issueToken(user);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public UserResponse updateUserRoles(String id, UserRoleUpdateRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        var roles = new HashSet<>(roleRepository.findAllById(request.getRoles()));
        // findAllById bỏ qua tên không tồn tại -> phải báo lỗi, nếu không gõ sai sẽ làm user mất quyền
        if (roles.size() != new HashSet<>(request.getRoles()).size()) {
            throw new AppException(ErrorCode.ROLE_NOT_FOUND);
        }
        checkNotRemovingOwnAdmin(user, roles);
        // Chỉ đá phiên khi quyền thực sự thay đổi
        if (!roleNames(user.getRoles()).equals(roleNames(roles))) {
            user.setRolesChangedAt(LocalDateTime.now());
        }
        user.setRoles(roles);

        return userMapper.toUserResponse(userRepository.save(user));
    }

    // Chặn admin tự gỡ quyền của mình, tránh hệ thống không còn ai quản trị
    private void checkNotRemovingOwnAdmin(User user, Set<Role> newRoles) {
        boolean removingAdmin = roleNames(user.getRoles()).contains(PredefinedRole.ADMIN_ROLE)
                && !roleNames(newRoles).contains(PredefinedRole.ADMIN_ROLE);

        if (removingAdmin && user.getUsername()
                .equals(SecurityContextHolder.getContext().getAuthentication().getName())) {
            throw new AppException(ErrorCode.CANNOT_REMOVE_OWN_ADMIN);
        }
    }

    private static Set<String> roleNames(Set<Role> roles) {
        return roles == null ? Set.of() : roles.stream().map(Role::getName).collect(Collectors.toSet());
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