package me.ihqqq.spring_blog.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Hồ sơ công khai: tuyệt đối không thêm email, ngày sinh hay role
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuthorProfileResponse {
    String username;
    String firstName;
    String lastName;
    String avatarUrl;
    String bio;
    long postCount;
}
