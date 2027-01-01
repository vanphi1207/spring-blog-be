package me.ihqqq.spring_blog.util;

import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;


public final class PageableUtils {

    public static final Set<String> POST_SORT_FIELDS =
            Set.of("createdAt", "updatedAt", "publishedAt", "title", "viewCount", "readingTime", "status");

    public static final Set<String> COMMENT_SORT_FIELDS = Set.of("createdAt", "updatedAt");

    public static final Set<String> USER_SORT_FIELDS =
            Set.of("createdAt", "updatedAt", "username", "email", "firstName", "lastName");

    private static final int MAX_SORT_ORDERS = 3;

    private PageableUtils() {}

    public static void validateSort(Pageable pageable, Set<String> allowedFields) {
        Sort sort = pageable.getSort();
        if (sort.stream().count() > MAX_SORT_ORDERS
                || sort.stream().anyMatch(order -> !allowedFields.contains(order.getProperty()))) {
            throw new AppException(ErrorCode.INVALID_SORT_FIELD);
        }
    }
}