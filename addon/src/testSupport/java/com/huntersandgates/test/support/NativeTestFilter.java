package com.huntersandgates.test.support;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** One test-only interpretation shared by both existing diagnostic selectors. */
public final class NativeTestFilter {
    private NativeTestFilter() {}
    public static Pattern pattern(String expression) {
        if (expression == null || expression.length() > 4096)
            throw new IllegalArgumentException("Diagnostic GameTest filter is too large");
        String value = expression.trim();
        if (value.contains(",")) {
            value = Arrays.stream(value.split(",")).map(String::trim).filter(term -> !term.isEmpty())
                    .map(Pattern::quote).collect(Collectors.joining("|"));
            if (value.isEmpty()) throw new IllegalArgumentException("Empty diagnostic GameTest terms");
        }
        return Pattern.compile(value, Pattern.CASE_INSENSITIVE);
    }
}
