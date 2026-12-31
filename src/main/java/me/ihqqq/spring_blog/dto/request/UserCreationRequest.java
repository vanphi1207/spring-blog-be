package me.ihqqq.spring_blog.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;
import me.ihqqq.spring_blog.validator.DobConstraint;
import me.ihqqq.spring_blog.validator.PasswordBytes;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserCreationRequest {

    @NotBlank(message = "USERNAME_REQUIRED")
    @Size(min = 4, max = 30, message = "USERNAME_INVALID")
    @Pattern(regexp = "^[A-Za-z0-9_]*$", message = "USERNAME_INVALID_CHARS")
    String username;

    @NotBlank(message = "PASSWORD_REQUIRED")
    @Size(min = 8, message = "INVALID_PASSWORD")
    @PasswordBytes
    String password;

    @Email(message = "INVALID_EMAIL")
    @NotBlank(message = "EMAIL_REQUIRED")
    String email;
    @Size(max = 100, message = "PERSON_NAME_TOO_LONG")
    String firstName;
    @Size(max = 100, message = "PERSON_NAME_TOO_LONG")
    String lastName;
    @DobConstraint(min = 18, message = "INVALID_DOB")
    LocalDate dob;


}