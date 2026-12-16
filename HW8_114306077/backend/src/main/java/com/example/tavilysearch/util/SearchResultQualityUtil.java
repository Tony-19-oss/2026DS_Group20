package com.example.tavilysearch.util;

import java.util.Locale;
import java.util.regex.Pattern;

public final class SearchResultQualityUtil {
    private static final Pattern AGGREGATE_URL = Pattern.compile(
            "(?i)/wiki/(?:blog:|category:|special:)"
                    + "|/(?:categor(?:y|ies)|tags?|archives?|recent[-_]?posts|"
                    + "recent[-_]?changes|search)(?:/|:|$)"
                    + "|/blog/(?:archive|page)(?:/|$)");
    private static final Pattern AGGREGATE_TITLE = Pattern.compile(
            "(?i)^\\s*(?:blog:\\s*)?(?:recent posts|latest posts|recent changes|"
                    + "all posts|all pages|search results?|archives?|categories|"
                    + "tag archive|list of (?:all )?(?:brawlers|heroes|maps|posts|pages))"
                    + "(?:\\b|\\s*[:|\\-])");

    private SearchResultQualityUtil() {
    }

    public static boolean isAggregatePage(String title, String url) {
        String normalizedUrl = url == null ? "" : url.toLowerCase(Locale.ROOT);
        String normalizedTitle = title == null ? "" : title;
        return AGGREGATE_URL.matcher(normalizedUrl).find()
                || AGGREGATE_TITLE.matcher(normalizedTitle).find();
    }
}
