package com.example.tavilysearch.util;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

public final class TargetEntityMatcher {
    private static final List<String> GAME_CONTEXT_TERMS = List.of(
            "brawl stars", "brawlstars", "brawler", "brawlers",
            "荒野亂鬥", "星徽", "極限威能", "配件", "寶石爭霸", "亂鬥足球",
            "荒野決鬥", "熱區爭奪", "金庫攻防戰", "賞金獵人", "排位", "獎盃",
            "star power", "hypercharge", "gem grab", "brawl ball", "showdown",
            "hot zone", "power league");

    private TargetEntityMatcher() {
    }

    public static int countPageOccurrences(String html, String summary, List<String> terms) {
        Document document = Jsoup.parse(html);
        String title = document.title();
        boolean snippetFallback = "true".equalsIgnoreCase(
                document.select("meta[name=brawl-snippet-fallback]").attr("content"));
        String body = snippetFallback || document.body() == null
                ? ""
                : document.body().text();
        String context = String.join("\n", title, body, summary == null ? "" : summary);
        if (!hasGameContext(context)) {
            return 0;
        }
        return countOccurrences(title, terms)
                + countOccurrences(body, terms)
                + countOccurrences(summary, terms);
    }

    public static boolean titleContainsTarget(String html, List<String> terms) {
        Document document = Jsoup.parse(html);
        String title = document.title();
        String body = document.body() == null ? "" : document.body().text();
        return hasGameContext(title + "\n" + body)
                && containsTarget(title, terms);
    }

    public static boolean containsRelevantTarget(
            String title,
            String content,
            List<String> terms) {
        String combinedText = String.join(
                "\n",
                title == null ? "" : title,
                content == null ? "" : content);
        return hasGameContext(combinedText) && containsTarget(combinedText, terms);
    }

    public static boolean hasGameContext(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalizedText = text.toLowerCase(Locale.ROOT);
        return GAME_CONTEXT_TERMS.stream().anyMatch(term ->
                countOccurrences(normalizedText, List.of(term)) > 0);
    }

    public static boolean containsTarget(String text, List<String> terms) {
        return countOccurrences(text, terms) > 0;
    }

    public static int countOccurrences(String text, List<String> terms) {
        if (text == null || text.isEmpty() || terms == null || terms.isEmpty()) {
            return 0;
        }
        String normalizedText = text.toLowerCase(Locale.ROOT);
        int count = 0;
        for (String term : terms) {
            if (term == null || term.isEmpty()) {
                continue;
            }
            String normalizedTerm = term.toLowerCase(Locale.ROOT);
            if (containsHan(normalizedTerm)) {
                int index = 0;
                while ((index = normalizedText.indexOf(normalizedTerm, index)) >= 0) {
                    count++;
                    index += normalizedTerm.length();
                }
            } else {
                String termPattern = Pattern.compile("\\s+")
                        .splitAsStream(normalizedTerm)
                        .map(Pattern::quote)
                        .collect(Collectors.joining("\\s+"));
                Pattern wholeWord = Pattern.compile(
                        "(?<![A-Za-z0-9])" + termPattern + "(?![A-Za-z0-9])");
                var matcher = wholeWord.matcher(normalizedText);
                while (matcher.find()) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean containsHan(String value) {
        return value.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN);
    }

}
