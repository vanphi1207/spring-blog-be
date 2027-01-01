package me.ihqqq.spring_blog.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuthenticationResponse {
    String token;
    boolean authenticated;

    // Chỉ để controller đặt cookie, không bao giờ nằm trong body
    @JsonIgnore
    @ToString.Exclude
    String refreshToken;
}
