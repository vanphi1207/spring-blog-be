package me.ihqqq.spring_blog.support;

import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

public final class ErrorAssertions {

    private ErrorAssertions() {}

    public static ErrorCode errorCodeOf(ThrowingCallable action) {
        try {
            action.call();
        } catch (AppException e) {
            return e.getErrorCode();
        } catch (Throwable t) {
            throw new AssertionError("Expected AppException but got: " + t, t);
        }
        throw new AssertionError("Expected AppException but nothing was thrown");
    }
}