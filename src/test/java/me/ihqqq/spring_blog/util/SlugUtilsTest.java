package me.ihqqq.spring_blog.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SlugUtilsTest {

    @Test
    void removesVietnameseAccents() {
        assertThat(SlugUtils.toSlug("Đường đến Spring Boot")).isEqualTo("duong-den-spring-boot");
    }

    @Test
    void trimsHyphensAtBothEnds() {
        assertThat(SlugUtils.toSlug("- Java -")).isEqualTo("java");
    }

    @ParameterizedTest
    @ValueSource(strings = {"日本語", "🎉🎉", "!!! - !!!"})
    void usesTheFallbackWhenNothingIsLeft(String title) {
        assertThat(SlugUtils.toUniqueSlug(title, "post", slug -> false)).isEqualTo("post");
    }

    @Test
    void addsASuffixUntilTheSlugIsFree() {
        Set<String> taken = Set.of("search", "search-1");

        assertThat(SlugUtils.toUniqueSlug("Search", "post", taken::contains)).isEqualTo("search-2");
    }

    @Test
    void longTitlesLeaveRoomForTheSuffix() {
        String title = "a".repeat(255);

        String slug = SlugUtils.toUniqueSlug(title, "post", "a".repeat(240)::equals);

        assertThat(slug).isEqualTo("a".repeat(240) + "-1");
    }
}