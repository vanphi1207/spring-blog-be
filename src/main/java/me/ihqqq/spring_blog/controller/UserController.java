package me.ihqqq.spring_blog.controller;

import jakarta.servlet.http.HttpServletResponse;
import me.ihqqq.spring_blog.config.RefreshCookie;
import org.springframework.http.HttpHeaders;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import com.nimbusds.jose.JOSEException;
import me.ihqqq.spring_blog.dto.request.ChangePasswordRequest;
import me.ihqqq.spring_blog.dto.request.UserCreationRequest;
import me.ihqqq.spring_blog.dto.request.UserProfileUpdateRequest;
import me.ihqqq.spring_blog.dto.request.UserRoleUpdateRequest;
import me.ihqqq.spring_blog.dto.request.UserUpdateRequest;
import me.ihqqq.spring_blog.dto.response.ApiResponse;
import me.ihqqq.spring_blog.dto.response.AuthenticationResponse;
import me.ihqqq.spring_blog.dto.response.AvatarSignatureResponse;
import me.ihqqq.spring_blog.dto.response.PageResponse;
import me.ihqqq.spring_blog.dto.response.UserResponse;
import me.ihqqq.spring_blog.service.CloudinaryService;
import me.ihqqq.spring_blog.service.UserService;
import me.ihqqq.spring_blog.util.PageableUtils;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserController {

    UserService userService;
    CloudinaryService cloudinaryService;
    RefreshCookie refreshCookie;

    @PostMapping
    ApiResponse<UserResponse> createUser(@RequestBody @Valid UserCreationRequest request) {
        ApiResponse<UserResponse> response = new ApiResponse<>();
        response.setResult(userService.createUser(request));
        return response;
    }

    @PutMapping("/{userId}")
    ApiResponse<UserResponse> updateUser(@PathVariable String userId, @RequestBody @Valid UserUpdateRequest request) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.updateUser(userId, request))
                .build();
    }

    @PatchMapping("/{userId}/roles")
    ApiResponse<UserResponse> updateUserRoles(@PathVariable String userId, @RequestBody @Valid UserRoleUpdateRequest request) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.updateUserRoles(userId, request))
                .build();
    }

    @PatchMapping("/my-profile")
    ApiResponse<UserResponse> updateMyProfile(@RequestBody @Valid UserProfileUpdateRequest request) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.updateMyProfile(request))
                .build();
    }

    // Bước 1: Client xin signature để upload thẳng lên Cloudinary
    @GetMapping("/my-profile/avatar/signature")
    ApiResponse<AvatarSignatureResponse> getAvatarUploadSignature() {
        return ApiResponse.<AvatarSignatureResponse>builder()
                .result(cloudinaryService.generateUploadSignature())
                .build();
    }

    // Bước 2: Sau khi client upload xong, gửi URL lên để lưu vào DB
    @PatchMapping("/my-profile/avatar")
    ApiResponse<UserResponse> updateAvatarUrl(@RequestParam String avatarUrl) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.updateAvatarUrl(avatarUrl))
                .build();
    }


    @GetMapping
    ApiResponse<PageResponse<UserResponse>> getAllUsers(
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        PageableUtils.validateSort(pageable, PageableUtils.USER_SORT_FIELDS);
        return ApiResponse.<PageResponse<UserResponse>>builder()
                .result(PageResponse.of(userService.getAllUsers(pageable)))
                .build();
    }

    @GetMapping("/{userId}")
    ApiResponse<UserResponse> getUserById(@PathVariable String userId) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.getUserById(userId))
                .build();
    }

    @DeleteMapping("/{userId}")
    ApiResponse<Void> deleteUserById(@PathVariable String userId) {
        userService.deleteUserById(userId);
        return ApiResponse.<Void>builder()
                .message("User has been deleted")
                .build();
    }

    @GetMapping("/my-info")
    ApiResponse<UserResponse> getMyInfo() {
        return ApiResponse.<UserResponse>builder()
                .result(userService.getMyInfo())
                .build();
    }

    /**
     * Đổi mật khẩu của chính mình. Các phiên cũ bị vô hiệu; phản hồi chứa token mới cho phiên hiện tại,
     * frontend phải thay token đang lưu bằng token này.
     */
    @PutMapping("/my-password")
    ApiResponse<AuthenticationResponse> changeMyPassword(@RequestBody @Valid ChangePasswordRequest request,
                                                         HttpServletResponse response)
            throws JOSEException {
        AuthenticationResponse result = userService.changeMyPassword(request);
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.create(result.getRefreshToken()));
        return ApiResponse.<AuthenticationResponse>builder()
                .result(result)
                .build();
    }

}