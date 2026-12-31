package me.ihqqq.spring_blog.util;

import java.text.Normalizer;
import java.util.function.Predicate;



public final class SlugUtils {

    private static final int MAX_BASE_LENGTH = 240;

    private SlugUtils() {}

    public static String toSlug(String input) {
        if(input == null || input.isBlank()) return "";

        String result = input.replace('đ', 'd').replace('Đ', 'D');
        String normalized = Normalizer.normalize(result, Normalizer.Form.NFD);

        return normalized
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .trim()
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");

    }

    public static String toUniqueSlug(String input, String fallback, Predicate<String> isTaken) {
        String baseSlug = toSlug(input);
        if (baseSlug.isEmpty()) {
            baseSlug = fallback;
        }

        if (baseSlug.length() > MAX_BASE_LENGTH) {
            baseSlug = baseSlug.substring(0, MAX_BASE_LENGTH).replaceAll("-$", "");
        }
        String slug = baseSlug;
        int counter = 1;
        while (isTaken.test(slug)) {
            slug = baseSlug + "-" + counter++;
        }
        return slug;
    }

}