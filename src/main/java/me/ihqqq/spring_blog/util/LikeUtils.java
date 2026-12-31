package me.ihqqq.spring_blog.util;

public final class LikeUtils {

    private LikeUtils() {}

    public static String escape(String value) {
        return value.replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}