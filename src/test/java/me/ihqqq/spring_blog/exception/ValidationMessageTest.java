package me.ihqqq.spring_blog.exception;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import me.ihqqq.spring_blog.dto.request.ResendVerificationRequest;
import me.ihqqq.spring_blog.dto.request.UserCreationRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationMessageTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private void assertMessagesAreErrorCodes(Object request) {
        var violations = validator.validate(request);

        assertThat(violations).isNotEmpty();
        violations.forEach(v -> assertThat(ErrorCode.values())
                .extracting(Enum::name)
                .contains(v.getMessage()));
    }

    @Test
    void emptyRegistrationUsesKnownErrorCodes() {
        assertMessagesAreErrorCodes(new UserCreationRequest());
    }

    @Test
    void emptyResendVerificationUsesKnownErrorCodes() {
        assertMessagesAreErrorCodes(new ResendVerificationRequest());
    }

    @Test
    void tooLongNamesAreRejectedAtRegistrationAndUpdate() {
        String name = "a".repeat(101);
        var creation = UserCreationRequest.builder().firstName(name).lastName(name).build();
        var update = me.ihqqq.spring_blog.dto.request.UserUpdateRequest.builder()
                .firstName(name).lastName(name).build();

        for (Object request : new Object[]{creation, update}) {
            assertThat(validator.validate(request))
                    .filteredOn(v -> v.getMessage().equals(ErrorCode.PERSON_NAME_TOO_LONG.name()))
                    .hasSize(2);
        }
    }
}