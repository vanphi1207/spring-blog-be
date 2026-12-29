package me.ihqqq.spring_blog.dto.request;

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

    // Không còn dùng để đổi mật khẩu: gửi hai trường này sẽ bị từ chối, hãy dùng PUT /users/my-password.
    // Giữ lại để nhận diện client cũ và báo lỗi rõ ràng thay vì lặng lẽ bỏ qua.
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