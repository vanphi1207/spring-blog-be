package me.ihqqq.spring_blog.exception;

import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import com.nimbusds.jose.JOSEException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.dto.response.ApiResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.ObjectError;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.text.ParseException;
import java.util.Map;

@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    public static final String MIN_ATTRIBUTES = "min";

    @ExceptionHandler(AppException.class)
    ResponseEntity<ApiResponse> handleAppException(AppException ex) {
        return build(ex.getErrorCode());
    }


    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        ErrorCode errorCode = ErrorCode.INVALID_KEY;
        Map<String, Object> attributes = null;

        ObjectError error = ex.getBindingResult().getAllErrors().stream().findFirst().orElse(null);

        if (error != null && error.getDefaultMessage() != null) {
            try {
                errorCode = ErrorCode.valueOf(error.getDefaultMessage());
                attributes = error.unwrap(ConstraintViolation.class).getConstraintDescriptor().getAttributes();
            } catch (IllegalArgumentException e) {
                log.warn("Validation message is not a known ErrorCode: {}", error.getDefaultMessage());
            }
        }

        String message = (attributes != null) ? mapAttribute(errorCode.getMessage(), attributes)
                : errorCode.getMessage();

        return ResponseEntity.status(errorCode.getStatusCode()).body(ApiResponse.builder()
                .code(errorCode.getCode())
                .message(message)
                .build());
    }

    // Ba lỗi dưới đây không kế thừa RuntimeException: không bắt thì Spring chuyển sang /error và trả sai mã
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return build(ErrorCode.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        return build(ErrorCode.UNSUPPORTED_MEDIA_TYPE);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiResponse> handleNoResource(NoResourceFoundException ex) {
        return build(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiResponse> handleUnreadableMessage(HttpMessageNotReadableException ex) {
        log.warn("Unreadable request body: {}", ex.getMessage());
        return build(ErrorCode.INVALID_REQUEST);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            ConstraintViolationException.class})
    ResponseEntity<ApiResponse> handleBadParameter(Exception ex) {
        log.warn("Bad request parameter: {}", ex.getMessage());
        return build(ErrorCode.INVALID_REQUEST);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return build(ErrorCode.DATA_CONFLICT);
    }

    @ExceptionHandler(ParseException.class)
    ResponseEntity<ApiResponse> handleParseException(ParseException ex) {
        return build(ErrorCode.UNAUTHENTICATED);
    }


    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiResponse> handleAccessDenied(AccessDeniedException ex) {
        return build(ErrorCode.UNAUTHORIZED);
    }

    @ExceptionHandler(ErrorResponseException.class)
    ResponseEntity<ApiResponse> handleErrorResponse(ErrorResponseException ex) {
        HttpStatusCode status = ex.getStatusCode();
        ErrorCode errorCode = status.is4xxClientError() ? ErrorCode.INVALID_REQUEST : ErrorCode.UNCATEGORIZED_EXCEPTION;
        return ResponseEntity.status(status).body(ApiResponse.builder()
                .code(errorCode.getCode())
                .message(errorCode.getMessage())
                .build());
    }

    @ExceptionHandler({RuntimeException.class, JOSEException.class})
    ResponseEntity<ApiResponse> handleUnexpected(Exception ex) {
        log.error("Unexpected exception: ", ex);
        return build(ErrorCode.UNCATEGORIZED_EXCEPTION);
    }

    private ResponseEntity<ApiResponse> build(ErrorCode errorCode) {
        return ResponseEntity.status(errorCode.getStatusCode()).body(ApiResponse.builder()
                .code(errorCode.getCode())
                .message(errorCode.getMessage())
                .build());
    }

    private static String mapAttribute(String message, Map<String, Object> attributes) {
        if (!attributes.containsKey(MIN_ATTRIBUTES)) {
            return message;
        }
        return message.replace("{" + MIN_ATTRIBUTES + "}", String.valueOf(attributes.get(MIN_ATTRIBUTES)));
    }
}