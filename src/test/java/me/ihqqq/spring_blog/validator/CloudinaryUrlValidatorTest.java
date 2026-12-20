package me.ihqqq.spring_blog.validator;

import me.ihqqq.spring_blog.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class CloudinaryUrlValidatorTest {

    private final CloudinaryUrlValidator validator = new CloudinaryUrlValidator("democloud");

    @ParameterizedTest
    @ValueSource(strings = {
            "https://res.cloudinary.com/democloud/image/upload/v1700000000/avatars/3f2a9c1e-77ab.jpg",
            "https://res.cloudinary.com/democloud/image/upload/avatars/abc123",
            "https://res.cloudinary.com/democloud/image/upload/f_auto,q_auto/v1/avatars/abc123.webp"
    })
    void acceptsAvatarUploadedToOwnCloud(String url) {
        assertThatCode(() -> validator.validateAvatar(url)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://res.cloudinary.com/democloud/image/upload/v1/avatars/a.jpg",
            "https://example.com/democloud/image/upload/v1/avatars/a.jpg",
            "https://res.cloudinary.com.evil.com/democloud/image/upload/v1/avatars/a.jpg",
            "https://res.cloudinary.com@evil.com/democloud/image/upload/v1/avatars/a.jpg",
            "https://res.cloudinary.com/othercloud/image/upload/v1/avatars/a.jpg",
            "https://res.cloudinary.com/democloud/image/upload/v1/thumbnails/a.jpg",
            "https://res.cloudinary.com/democloud/image/upload/v1/avatars/../x.jpg",
            "https://res.cloudinary.com/democloud/image/upload/../avatars/a.jpg",
            "https://res.cloudinary.com/democloud/image/upload/v1/avatars/a.php.jpg",
            "https://res.cloudinary.com/democloud/image/upload/v1/avatars/a.jpg?x=1",
            "https://res.cloudinary.com/democloud/image/upload/v1/avatars/a.jpg#frag",
            "https://res.cloudinary.com:8443/democloud/image/upload/v1/avatars/a.jpg",
            "javascript:alert(1)",
            "not a url at all"
    })
    void rejectsSuspiciousAvatarUrls(String url) {
        assertThat(errorCodeOf(() -> validator.validateAvatar(url))).isEqualTo(ErrorCode.INVALID_IMAGE_URL);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void avatarIsRequired(String url) {
        assertThat(errorCodeOf(() -> validator.validateAvatar(url))).isEqualTo(ErrorCode.INVALID_IMAGE_URL);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void thumbnailMayBeBlank(String url) {
        assertThatCode(() -> validator.validateThumbnail(url)).doesNotThrowAnyException();
    }

    @Test
    void thumbnailMustUseThumbnailsFolder() {
        String ok = "https://res.cloudinary.com/democloud/image/upload/v1/thumbnails/a1b2.png";
        String wrongFolder = "https://res.cloudinary.com/democloud/image/upload/v1/avatars/a1b2.png";

        assertThatCode(() -> validator.validateThumbnail(ok)).doesNotThrowAnyException();
        assertThat(errorCodeOf(() -> validator.validateThumbnail(wrongFolder)))
                .isEqualTo(ErrorCode.INVALID_IMAGE_URL);
    }

    @Test
    void rejectsOverlongUrl() {
        String url = "https://res.cloudinary.com/democloud/image/upload/v1/avatars/" + "a".repeat(500);

        assertThat(errorCodeOf(() -> validator.validateAvatar(url))).isEqualTo(ErrorCode.INVALID_IMAGE_URL);
    }
}