package me.ihqqq.spring_blog.exception;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum ErrorCode {
    UNCATEGORIZED_EXCEPTION(9999, "Uncategorized error", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_KEY(1001, "Invalid key", HttpStatus.BAD_REQUEST),
    INVALID_REQUEST(1049, "Invalid request", HttpStatus.BAD_REQUEST),
    INVALID_SORT_FIELD(1051, "Unsupported sort field", HttpStatus.BAD_REQUEST),
    DATA_CONFLICT(1050, "The request conflicts with existing data", HttpStatus.CONFLICT),
    USER_EXISTED(1002, "User already existed", HttpStatus.BAD_REQUEST),
    USER_NOT_FOUND(1003, "User not found", HttpStatus.BAD_REQUEST),
    USERNAME_INVALID(1004, "Username must be between 4 and 30 characters", HttpStatus.BAD_REQUEST),
    INVALID_PASSWORD(1005, "Password must be at least {min} characters", HttpStatus.BAD_REQUEST),
    UNAUTHENTICATED(1006, "Unauthenticated", HttpStatus.UNAUTHORIZED),
    UNAUTHORIZED(1007, "You do not have permission", HttpStatus.FORBIDDEN),
    INVALID_DOB(1008, "Your age must be at least {min}", HttpStatus.BAD_REQUEST),
    UPLOAD_FAILED(1009, "File upload failed", HttpStatus.INTERNAL_SERVER_ERROR),
    FILE_TOO_LARGE(1010, "File size must be not exceed 5MB", HttpStatus.BAD_REQUEST),
    INVALID_FILE_TYPE(1011, "Only JPEG, PNG and WebP images are allowed", HttpStatus.BAD_REQUEST),
    POST_NOT_FOUND(1012, "Post not found", HttpStatus.NOT_FOUND),
    TITLE_REQUIRED(1013, "Title is required", HttpStatus.BAD_REQUEST),
    TITLE_TOO_LONG(1021, "Title must not exceed 255 characters", HttpStatus.BAD_REQUEST),
    CONTENT_REQUIRED(1022, "Content is required", HttpStatus.BAD_REQUEST),
    EXCERPT_TOO_LONG(1023, "Excerpt must not exceed 500 characters", HttpStatus.BAD_REQUEST),
    COMMENT_NOT_FOUND(1024, "Comment not found", HttpStatus.NOT_FOUND),
    COMMENT_CONTENT_REQUIRED(1025, "Comment content is required", HttpStatus.BAD_REQUEST),
    COMMENT_CONTENT_TOO_LONG(1026, "Comment content must not exceed 2000 characters", HttpStatus.BAD_REQUEST),
    CANNOT_COMMENT_ON_UNPUBLISHED_POST(1027, "Cannot comment on an unpublished post", HttpStatus.BAD_REQUEST),
    NESTED_REPLY_NOT_ALLOWED(1028, "Nested replies are not allowed", HttpStatus.BAD_REQUEST),
    EMAIL_NOT_VERIFIED(1029, "Please verify your email before logging in", HttpStatus.FORBIDDEN),
    EMAIL_ALREADY_VERIFIED(1030, "Email is already verified", HttpStatus.BAD_REQUEST),
    INVALID_VERIFICATION_TOKEN(1031, "Invalid or expired verification token", HttpStatus.BAD_REQUEST),
    EMAIL_SEND_FAILED(1032, "Failed to send verification email", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_EMAIL(1033, "Invalid email address", HttpStatus.BAD_REQUEST),

    // Category
    CATEGORY_NOT_FOUND(1034, "Category not found", HttpStatus.NOT_FOUND),
    CATEGORY_NAME_EXISTED(1035, "Category name already exists", HttpStatus.BAD_REQUEST),
    CATEGORY_NAME_REQUIRED(1036, "Category name is required", HttpStatus.BAD_REQUEST),
    CATEGORY_NAME_TOO_LONG(1037, "Category name must not exceed 100 characters", HttpStatus.BAD_REQUEST),
    CATEGORY_DESCRIPTION_TOO_LONG(1038, "Category description must not exceed 500 characters", HttpStatus.BAD_REQUEST),

    // Tag
    TAG_NOT_FOUND(1039, "Tag not found", HttpStatus.NOT_FOUND),
    TAG_NAME_EXISTED(1040, "Tag name already exists", HttpStatus.BAD_REQUEST),
    TAG_NAME_REQUIRED(1041, "Tag name is required", HttpStatus.BAD_REQUEST),
    TAG_NAME_TOO_LONG(1042, "Tag name must not exceed 50 characters", HttpStatus.BAD_REQUEST),
    TAG_LIMIT_EXCEEDED(1043, "A post cannot have more than 10 tags", HttpStatus.BAD_REQUEST),

    // User
    CANNOT_DELETE_SELF(1044, "You cannot delete your own account", HttpStatus.BAD_REQUEST),

    // Auth
    INVALID_CREDENTIALS(1045, "Invalid username or password", HttpStatus.UNAUTHORIZED),
    INVALID_CURRENT_PASSWORD(1047, "Current password is incorrect", HttpStatus.BAD_REQUEST),
    TOO_MANY_REQUESTS(1048, "Too many requests, please try again later", HttpStatus.TOO_MANY_REQUESTS),
    INVALID_RESET_TOKEN(1052, "Password reset link is invalid or has expired", HttpStatus.BAD_REQUEST),
    PASSWORD_REQUIRED(1053, "Password is required", HttpStatus.BAD_REQUEST),
    USE_CHANGE_PASSWORD_ENDPOINT(1054, "Use PUT /users/my-password to change your password", HttpStatus.BAD_REQUEST),
    USERNAME_REQUIRED(1055, "Username is required", HttpStatus.BAD_REQUEST),
    USERNAME_INVALID_CHARS(1056, "Username may only contain letters, digits and underscores", HttpStatus.BAD_REQUEST),
    PASSWORD_TOO_LONG(1057, "Password is too long (maximum 72 bytes)", HttpStatus.BAD_REQUEST),
    ROLE_NOT_FOUND(1058, "One or more roles do not exist", HttpStatus.BAD_REQUEST),
    CANNOT_REMOVE_OWN_ADMIN(1059, "You cannot remove your own admin role", HttpStatus.BAD_REQUEST),
    EMAIL_REQUIRED(1060, "Email is required", HttpStatus.BAD_REQUEST),
    ROLE_EXISTED(1061, "Role already exists", HttpStatus.CONFLICT),
    PERMISSION_NOT_FOUND(1062, "One or more permissions do not exist", HttpStatus.BAD_REQUEST),
    PERSON_NAME_TOO_LONG(1063, "First name and last name must be at most 100 characters", HttpStatus.BAD_REQUEST),
    BIO_TOO_LONG(1064, "Bio must be at most 1000 characters", HttpStatus.BAD_REQUEST),
    METHOD_NOT_ALLOWED(1065, "HTTP method is not supported for this endpoint", HttpStatus.METHOD_NOT_ALLOWED),
    UNSUPPORTED_MEDIA_TYPE(1066, "Content type is not supported", HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    RESOURCE_NOT_FOUND(1067, "Resource not found", HttpStatus.NOT_FOUND),
    PERMISSION_EXISTED(1068, "Permission already exists", HttpStatus.CONFLICT),
    AUTHOR_NOT_FOUND(1071, "Author not found", HttpStatus.NOT_FOUND),

    // Kiểm duyệt
    POST_HIDDEN(1069, "This post was hidden by an administrator", HttpStatus.FORBIDDEN),
    INVALID_POST_STATUS(1070, "Post status is not allowed for this action", HttpStatus.BAD_REQUEST),

    // Media
    INVALID_IMAGE_URL(1046, "Image URL must be an image uploaded through the application", HttpStatus.BAD_REQUEST),
    ;



    int code;
    String message;
    HttpStatusCode statusCode;

    ErrorCode(int code, String message, HttpStatusCode statusCode) {
        this.code = code;
        this.message = message;
        this.statusCode = statusCode;
    }
}