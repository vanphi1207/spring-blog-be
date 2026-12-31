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

    String password;

    String currentPassword;

    @Size(max = 100, message = "PERSON_NAME_TOO_LONG")
    String firstName;
    @Size(max = 100, message = "PERSON_NAME_TOO_LONG")
    String lastName;

    @Size(max = 1000, message = "BIO_TOO_LONG")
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