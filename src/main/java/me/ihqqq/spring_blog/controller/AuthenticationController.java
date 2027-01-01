package me.ihqqq.spring_blog.controller;

import jakarta.servlet.http.HttpServletResponse;
import me.ihqqq.spring_blog.config.RefreshCookie;
import org.springframework.http.HttpHeaders;
import com.nimbusds.jose.JOSEException;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import me.ihqqq.spring_blog.dto.request.*;
import me.ihqqq.spring_blog.dto.response.ApiResponse;
import me.ihqqq.spring_blog.dto.response.AuthenticationResponse;
import me.ihqqq.spring_blog.dto.response.IntrospectResponse;
import me.ihqqq.spring_blog.service.AuthenticationService;
import me.ihqqq.spring_blog.service.EmailVerificationService;
import me.ihqqq.spring_blog.service.PasswordResetService;
import org.springframework.web.bind.annotation.*;

import java.text.ParseException;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationController {

    AuthenticationService authenticationService;
    EmailVerificationService emailVerificationService;
    PasswordResetService passwordResetService;

    RefreshCookie refreshCookie;

    @PostMapping("/token")
    ApiResponse<AuthenticationResponse> authenticate(@RequestBody @Valid AuthenticationRequest request,
                                                     HttpServletResponse response)
            throws JOSEException {
        return withCookie(authenticationService.authenticate(request), response);
    }

    @PostMapping("/introspect")
    ApiResponse<IntrospectResponse>  introspect(@RequestBody IntrospectRequest request)
            throws JOSEException, ParseException {
        var result = authenticationService.introspect(request);
        return ApiResponse.<IntrospectResponse>builder()
                .result(result)
                .build();
    }

    @PostMapping("/logout")
    ApiResponse<Void> logout(@CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken,
                             @RequestBody(required = false) LogoutRequest request,
                             HttpServletResponse response)
            throws ParseException, JOSEException {
        authenticationService.logout(refreshToken, request != null ? request.getToken() : null);
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.clear());
        return ApiResponse.<Void>builder()
                .build();
    }

    @PostMapping("/refresh")
    ApiResponse<AuthenticationResponse> refresh(
            @CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken,
            HttpServletResponse response)
            throws JOSEException {
        return withCookie(authenticationService.refreshToken(refreshToken), response);
    }

    private ApiResponse<AuthenticationResponse> withCookie(AuthenticationResponse result,
                                                           HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.create(result.getRefreshToken()));
        return ApiResponse.<AuthenticationResponse>builder()
                .result(result)
                .build();
    }

    /**
     * User nhận link trong email -> xác thực tài khoản
     */
    @PostMapping("/verify-email")
    ApiResponse<Void> verifyEmail(@RequestBody @Valid VerifyEmailRequest request) {
        emailVerificationService.verifyEmail(request.getToken());
        return ApiResponse.<Void>builder()
                .message("Email verified successfully, you can now log in")
                .build();
    }

    /**
     * Gửi lại email xác thực nếu link cũ hết hạn
     */
    @PostMapping("/resend-verification")
    ApiResponse<Void> resendVerificationEmail(@RequestBody @Valid ResendVerificationRequest request) {
        emailVerificationService.resendVerificationEmail(request.getEmail());
        return ApiResponse.<Void>builder()
                .message("If the email is registered and not yet verified, a verification email has been sent.")
                .build();
    }

    /**
     * Quên mật khẩu: gửi link đặt lại mật khẩu về email (nếu email có tài khoản)
     */
    @PostMapping("/forgot-password")
    ApiResponse<Void> forgotPassword(@RequestBody @Valid ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.getEmail());
        return ApiResponse.<Void>builder()
                .message("If the email is registered, a password reset link has been sent.")
                .build();
    }

    /**
     * Đặt mật khẩu mới bằng token trong link email
     */
    @PostMapping("/reset-password")
    ApiResponse<Void> resetPassword(@RequestBody @Valid ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.getToken(), request.getNewPassword());
        return ApiResponse.<Void>builder()
                .message("Password has been reset successfully, you can now log in")
                .build();
    }

}