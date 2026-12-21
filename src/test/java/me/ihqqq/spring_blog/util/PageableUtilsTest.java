package me.ihqqq.spring_blog.util;

import me.ihqqq.spring_blog.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class PageableUtilsTest {

    @Test
    void allowsWhitelistedFields() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("viewCount").descending());

        assertThatCode(() -> PageableUtils.validateSort(pageable, PageableUtils.POST_SORT_FIELDS))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsUnsorted() {
        Pageable pageable = PageRequest.of(0, 10);

        assertThatCode(() -> PageableUtils.validateSort(pageable, PageableUtils.POST_SORT_FIELDS))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsNestedSensitiveField() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("author.password"));

        assertThat(errorCodeOf(() -> PageableUtils.validateSort(pageable, PageableUtils.POST_SORT_FIELDS)))
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
    }

    @Test
    void rejectsUnknownField() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("doesNotExist"));

        assertThat(errorCodeOf(() -> PageableUtils.validateSort(pageable, PageableUtils.POST_SORT_FIELDS)))
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
    }

    @Test
    void commentsOnlyAllowDateFields() {
        Pageable byTitle = PageRequest.of(0, 10, Sort.by("title"));
        Pageable byDate = PageRequest.of(0, 10, Sort.by("createdAt"));

        assertThat(errorCodeOf(() -> PageableUtils.validateSort(byTitle, PageableUtils.COMMENT_SORT_FIELDS)))
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
        assertThatCode(() -> PageableUtils.validateSort(byDate, PageableUtils.COMMENT_SORT_FIELDS))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsTooManySortOrders() {
        Pageable pageable = PageRequest.of(0, 10,
                Sort.by("title", "viewCount", "createdAt", "updatedAt"));

        assertThat(errorCodeOf(() -> PageableUtils.validateSort(pageable, PageableUtils.POST_SORT_FIELDS)))
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
    }

    @Test
    void usersCanBeSortedByProfileFieldsButNeverByPasswordOrRoles() {
        Pageable byName = PageRequest.of(0, 10, Sort.by("username"));
        Pageable byPassword = PageRequest.of(0, 10, Sort.by("password"));
        Pageable byRole = PageRequest.of(0, 10, Sort.by("roles.name"));

        assertThatCode(() -> PageableUtils.validateSort(byName, PageableUtils.USER_SORT_FIELDS))
                .doesNotThrowAnyException();
        assertThat(errorCodeOf(() -> PageableUtils.validateSort(byPassword, PageableUtils.USER_SORT_FIELDS)))
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
        assertThat(errorCodeOf(() -> PageableUtils.validateSort(byRole, PageableUtils.USER_SORT_FIELDS)))
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
    }
}