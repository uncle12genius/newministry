package com.ministry.api.common.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SlugUtils {

    private static final Pattern NON_LATIN = Pattern.compile("[^\\w-]");
    private static final Pattern WHITESPACE = Pattern.compile("[\\s_]+");
    private static final Pattern MULTI_HYPHEN = Pattern.compile("-{2,}");

    private SlugUtils() {}

    public static String toSlug(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD);
        String withoutWhitespace = WHITESPACE.matcher(normalized).replaceAll("-");
        String cleaned = NON_LATIN.matcher(withoutWhitespace).replaceAll("");
        String collapsed = MULTI_HYPHEN.matcher(cleaned).replaceAll("-");
        return collapsed.replaceAll("^-|-$", "").toLowerCase(Locale.ROOT);
    }
}
