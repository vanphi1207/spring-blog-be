package me.ihqqq.spring_blog.dto.request;

import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;
import me.ihqqq.spring_blog.validator.DobConstraint;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserUpdateRequest {

    // Mật khẩu mới (bỏ trống = không đổi). Khi đổi bắt buộc kèm currentPassword
    @Size(min = 8, message = "INVALID_PASSWORD")
    String password;

    String currentPassword;

    String firstName;
    String lastName;

    String bio;
    String avatarUrl;

    @DobConstraint(min = 18, message = "INVALID_DOB")
    LocalDate dob;

    // Chuỗi rỗng/khoảng trắng coi như không gửi, tránh form gửi "" bị báo sai độ dài
    public void setPassword(String password) {
        this.password = (password == null || password.isBlank()) ? null : password;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = (currentPassword == null || currentPassword.isBlank()) ? null : currentPassword;
    }
}