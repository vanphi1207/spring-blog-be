package me.ihqqq.spring_blog.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuthenticationRequest {
    @NotBlank(message = "INVALID_CREDENTIALS")
    String username;
    @NotBlank(message = "INVALID_CREDENTIALS")
    String password;
}