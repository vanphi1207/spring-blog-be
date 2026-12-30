package me.ihqqq.spring_blog.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import me.ihqqq.spring_blog.dto.request.UserCreationRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserCreationRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    public static List<String> errorsOf(String username, String password) {
        UserCreationRequest request = UserCreationRequest.builder()
                .username(username)
                .password(password)
                .email("bob@example.com")
                .build();
        return validator.validate(request).stream().map(ConstraintViolation::getMessage).toList();
    }

    @Test
    void acceptsAValidRequest() {
        assertThat(errorsOf("bob_2026", "password-123")).isEmpty();
    }

    @Test
    void rejectsMissingUsernameAndPassword() {
        assertThat(errorsOf(null, null))
                .containsExactlyInAnyOrder("USERNAME_REQUIRED", "PASSWORD_REQUIRED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"<b>bob</b>", "evil.test/nhan-qua", "bob smith", "bob@mail", "bình_an"})
    void rejectsUsernamesWithOtherCharacters(String username) {
        assertThat(errorsOf(username, "password-123")).containsExactly("USERNAME_INVALID_CHARS");
    }

    @ParameterizedTest
    @ValueSource(strings = {"bob", "abcdefghijklmnopqrstuvwxyz_12345"})
    void rejectsUsernamesThatAreTooShortOrTooLong(String username) {
        assertThat(errorsOf(username, "password-123")).containsExactly("USERNAME_INVALID");
    }

    @Test
    void limitsPasswordsByBytesNotCharacters() {
        assertThat(errorsOf("bob_2026", "a".repeat(72))).isEmpty();
        assertThat(errorsOf("bob_2026", "a".repeat(73))).containsExactly("PASSWORD_TOO_LONG");
        assertThat(errorsOf("bob_2026", "ệ".repeat(24))).isEmpty();
        assertThat(errorsOf("bob_2026", "ệ".repeat(25))).containsExactly("PASSWORD_TOO_LONG");
    }
}