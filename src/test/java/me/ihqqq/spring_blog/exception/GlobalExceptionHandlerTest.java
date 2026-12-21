package me.ihqqq.spring_blog.exception;

import com.nimbusds.jose.JOSEException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import me.ihqqq.spring_blog.dto.request.AuthenticationRequest;
import me.ihqqq.spring_blog.dto.request.ResetPasswordRequest;
import me.ihqqq.spring_blog.dto.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.HttpInputMessage;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Method;
import java.text.ParseException;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final SpringValidatorAdapter validator =
            new SpringValidatorAdapter(Validation.buildDefaultValidatorFactory().getValidator());

    static class PlainRequest {
        @NotBlank
        String name;
    }

    @SuppressWarnings("unused")
    void endpoint(Object request) {}

    private MethodArgumentNotValidException invalid(Object dto) throws Exception {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(dto, "request");
        validator.validate(dto, result);
        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("endpoint", Object.class);
        return new MethodArgumentNotValidException(new MethodParameter(method, 0), result);
    }

    private static void assertResponse(ResponseEntity<ApiResponse> response, HttpStatus status, ErrorCode code) {
        assertThat(response.getStatusCode().value()).isEqualTo(status.value());
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(code.getCode());
    }


    @Test
    void validationMessageThatIsAnErrorCodeIsMappedAndMinIsFilledIn() throws Exception {
        var dto = ResetPasswordRequest.builder().token("t").newPassword("short").build();

        var response = handler.handleMethodArgumentNotValidException(invalid(dto));

        assertResponse(response, HttpStatus.BAD_REQUEST, ErrorCode.INVALID_PASSWORD);
        assertThat(response.getBody().getMessage()).isEqualTo("Password must be at least 8 characters");
    }

    @Test
    void messageWithoutPlaceholderIsNotPollutedWithNull() throws Exception {
        var dto = ResetPasswordRequest.builder().token("t").newPassword(null).build();

        var response = handler.handleMethodArgumentNotValidException(invalid(dto));

        assertResponse(response, HttpStatus.BAD_REQUEST, ErrorCode.PASSWORD_REQUIRED);
        assertThat(response.getBody().getMessage()).isEqualTo("Password is required").doesNotContain("null");
    }

    @Test
    void blankLoginFieldsReturnInvalidCredentialsNotAServerError() throws Exception {
        var dto = AuthenticationRequest.builder().username("").password(null).build();

        var response = handler.handleMethodArgumentNotValidException(invalid(dto));

        assertResponse(response, HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void validationMessageThatIsNotAnErrorCodeFallsBackToInvalidKey() throws Exception {
        var response = handler.handleMethodArgumentNotValidException(invalid(new PlainRequest()));

        assertResponse(response, HttpStatus.BAD_REQUEST, ErrorCode.INVALID_KEY);
    }


    @Test
    void appExceptionUsesTheStatusOfItsErrorCode() {
        var response = handler.handleAppException(new AppException(ErrorCode.POST_NOT_FOUND));

        assertResponse(response, HttpStatus.valueOf(ErrorCode.POST_NOT_FOUND.getStatusCode().value()),
                ErrorCode.POST_NOT_FOUND);
    }

    @Test
    void malformedJsonIsABadRequest() {
        var ex = new HttpMessageNotReadableException("bad json", mock(HttpInputMessage.class));

        assertResponse(handler.handleUnreadableMessage(ex), HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST);
    }

    @Test
    void constraintViolationOnParametersIsABadRequest() {
        var ex = new ConstraintViolationException("size must be positive", Set.of());

        assertResponse(handler.handleBadParameter(ex), HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST);
    }

    @Test
    void duplicateOrConflictingDataIsA409() {
        var ex = new DataIntegrityViolationException("Duplicate entry");

        assertResponse(handler.handleDataIntegrity(ex), HttpStatus.CONFLICT, ErrorCode.DATA_CONFLICT);
    }

    @Test
    void garbageJwtIsUnauthenticatedNotAServerError() {
        assertResponse(handler.handleParseException(new ParseException("Invalid JWT serialization", 0)),
                HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED);
    }

    @Test
    void accessDeniedIsForbidden() {
        assertResponse(handler.handleAccessDenied(new AccessDeniedException("no")),
                HttpStatus.FORBIDDEN, ErrorCode.UNAUTHORIZED);
    }

    @Test
    void springResponseStatusExceptionsKeepTheirOwnStatus() {
        var notFound = handler.handleErrorResponse(new ResponseStatusException(HttpStatus.NOT_FOUND));
        var badGateway = handler.handleErrorResponse(new ResponseStatusException(HttpStatus.BAD_GATEWAY));

        assertResponse(notFound, HttpStatus.NOT_FOUND, ErrorCode.INVALID_REQUEST);
        assertResponse(badGateway, HttpStatus.BAD_GATEWAY, ErrorCode.UNCATEGORIZED_EXCEPTION);
    }


    @Test
    void unexpectedRuntimeExceptionIsA500AndDoesNotLeakDetails() {
        var response = handler.handleUnexpected(new IllegalStateException("db password is hunter2"));

        assertResponse(response, HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.UNCATEGORIZED_EXCEPTION);
        assertThat(response.getBody().getMessage()).doesNotContain("hunter2");
    }

    @Test
    void signingFailuresAreServerErrors() {
        assertResponse(handler.handleUnexpected(new JOSEException("key problem")),
                HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.UNCATEGORIZED_EXCEPTION);
    }
}