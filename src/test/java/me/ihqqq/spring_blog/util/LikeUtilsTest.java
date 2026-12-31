package me.ihqqq.spring_blog.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LikeUtilsTest {

    @Test
    void escapesLikeWildcards() {
        assertThat(LikeUtils.escape("100%")).isEqualTo("100!%");
        assertThat(LikeUtils.escape("snake_case")).isEqualTo("snake!_case");
    }

    @Test
    void escapesTheEscapeCharacterItself() {
        assertThat(LikeUtils.escape("wow!%")).isEqualTo("wow!!!%");
    }

    @Test
    void leavesNormalTextUnchanged() {
        assertThat(LikeUtils.escape("Spring Boot")).isEqualTo("Spring Boot");
    }
}