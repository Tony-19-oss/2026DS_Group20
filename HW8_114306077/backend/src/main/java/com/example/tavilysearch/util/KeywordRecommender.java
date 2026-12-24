package com.example.tavilysearch.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class KeywordRecommender {

    public static final int DEFAULT_TOP_K = 3;
    private static final double CONTAINS_BONUS = 2.0;
    private static final Set<String> CORE_GAME_KEYWORDS = Set.of(
            "荒野亂鬥", "brawl stars", "寶石爭霸戰", "亂鬥足球",
            "荒野決鬥", "排位", "極限威能", "星徽");

    private KeywordRecommender() {
    }

    public static List<String> recommend(String query, Collection<String> gameKeywords) {
        return recommend(query, gameKeywords, DEFAULT_TOP_K);
    }

    public static List<String> recommend(
            String query,
            Collection<String> gameKeywords,
            int topK) {
        if (query == null || query.isBlank()
                || gameKeywords == null || gameKeywords.isEmpty()
                || topK <= 0) {
            return List.of();
        }

        String normalizedQuery = normalize(query);
        int queryLength = normalizedQuery.codePointCount(0, normalizedQuery.length());
        Set<String> seen = new HashSet<>();
        List<Candidate> candidates = new ArrayList<>();

        for (String keyword : gameKeywords) {
            if (keyword == null || keyword.isBlank()) {
                continue;
            }
            String trimmedKeyword = keyword.trim();
            String normalizedKeyword = normalize(trimmedKeyword);

            if (normalizedKeyword.equals(normalizedQuery) || !seen.add(normalizedKeyword)) {
                continue;
            }

            double score = levenshteinDistance(normalizedQuery, normalizedKeyword);
            if (normalizedKeyword.contains(normalizedQuery)
                    || normalizedQuery.contains(normalizedKeyword)) {
                score -= CONTAINS_BONUS;
            }

            int keywordLength = normalizedKeyword.codePointCount(0, normalizedKeyword.length());
            int lengthDiff = Math.abs(keywordLength - queryLength);
            boolean isCore = CORE_GAME_KEYWORDS.contains(normalizedKeyword);
            candidates.add(new Candidate(trimmedKeyword, score, lengthDiff, isCore));
        }

        candidates.sort(Comparator
                .comparingDouble(Candidate::score)
                .thenComparingInt(Candidate::lengthDiff)
                .thenComparing(Candidate::coreKeyword, Comparator.reverseOrder())
                .thenComparing(Candidate::keyword, String.CASE_INSENSITIVE_ORDER));

        return candidates.stream()
                .limit(topK)
                .map(Candidate::keyword)
                .toList();
    }

    public static int levenshteinDistance(String first, String second) {
        int[] a = first.codePoints().toArray();
        int[] b = second.codePoints().toArray();
        int m = a.length;
        int n = b.length;

        int[][] dp = new int[m + 1][n + 1];
        for (int i = 0; i <= m; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= n; j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                int cost = (a[i - 1] == b[j - 1]) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost);
            }
        }
        return dp[m][n];
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private record Candidate(
            String keyword,
            double score,
            int lengthDiff,
            boolean coreKeyword) {
    }
}
