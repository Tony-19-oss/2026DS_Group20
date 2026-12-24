package com.example.tavilysearch.controller;

import com.example.tavilysearch.datastructure.Node;
import com.example.tavilysearch.pattern.ViewControl;
import com.example.tavilysearch.service.KeywordMapper;
import com.example.tavilysearch.service.SearchException;
import com.example.tavilysearch.util.KeywordRecommender;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class SearchController {

    private static final Set<String> GAME_TERMS = Set.of(
            "寶石爭霸", "亂鬥足球", "荒野生死鬥", "荒野決鬥", "星徽", "配件",
            "極限威能", "排位", "天梯", "造型", "改版", "克制", "最強", "tier");

    private final ViewControl viewControl;
    private final KeywordMapper keywordMapper;

    public SearchController(ViewControl viewControl, KeywordMapper keywordMapper) {
        this.viewControl = viewControl;
        this.keywordMapper = keywordMapper;
    }

    @GetMapping("/")
    public String search(
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "afterDate", required = false) String afterDate,
            Model model) {
        String normalizedQuery = query == null ? "" : query.trim();
        String normalizedAfterDate = afterDate == null || afterDate.isBlank()
                ? ""
                : afterDate.trim();
        model.addAttribute("query", normalizedQuery);
        model.addAttribute("afterDate", normalizedAfterDate);
        model.addAttribute("results", List.of());
        model.addAttribute("searched", false);
        model.addAttribute("expandedSearchNotice", false);
        model.addAttribute("recommendedKeywords", List.of());
        boolean isOutOfDomain = query != null
                && !normalizedQuery.isBlank()
                && isOutOfDomain(normalizedQuery);
        model.addAttribute("isOutOfDomain", isOutOfDomain);

        if (query != null) {
            try {
                List<Node> results = viewControl.handleSearchRequest(normalizedQuery, normalizedAfterDate);
                model.addAttribute("results", results);
                model.addAttribute("searched", true);
                boolean noExactMatch = !normalizedQuery.isBlank()
                        && !viewControl.isKnownKeyword(normalizedQuery);
                boolean lowScoringUnknownQuery = noExactMatch
                        && !results.isEmpty()
                        && results.get(0).getSum() < 15.0;
                model.addAttribute("expandedSearchNotice", lowScoringUnknownQuery);
                if (isOutOfDomain || noExactMatch || results.isEmpty()) {
                    List<String> recommendedKeywords = KeywordRecommender.recommend(
                            normalizedQuery,
                            keywordMapper.getAllKeywords(),
                            3);
                    model.addAttribute("recommendedKeywords", recommendedKeywords);
                }
                if (results.isEmpty()) {
                    model.addAttribute("popupMessage", "目前沒有找到戰術資料，請稍後再試或調整版本篩選。");
                }
            } catch (IllegalArgumentException | SearchException | IllegalStateException exception) {
                String message = exception.getMessage() == null || exception.getMessage().isBlank()
                        ? "搜尋暫時無法完成，請稍後再試。"
                        : exception.getMessage();
                model.addAttribute("error", message);
                model.addAttribute("popupMessage", message);
            }
        }

        return "index";
    }

    private boolean isOutOfDomain(String query) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.contains("荒野") || normalizedQuery.contains("brawl")) {
            return false;
        }

        Set<String> knownTerms = new HashSet<>(keywordMapper.getKnownTerms());
        knownTerms.addAll(GAME_TERMS);
        for (String term : knownTerms) {
            String normalizedTerm = normalize(term);
            if (normalizedQuery.contains(normalizedTerm)
                    || normalizedTerm.contains(normalizedQuery)
                    || hasCloseMatch(query, term)) {
                return false;
            }
        }
        return true;
    }

    private boolean hasCloseMatch(String query, String knownTerm) {
        String normalizedTerm = normalize(knownTerm);
        if (normalizedTerm.isEmpty()) {
            return false;
        }
        List<String> candidates = new ArrayList<>();
        candidates.add(normalize(query));
        for (String token : query.split("[^\\p{L}\\p{N}]+")) {
            if (!token.isBlank()) {
                candidates.add(normalize(token));
            }
        }
        return candidates.stream()
                .anyMatch(candidate -> lcsSimilarity(candidate, normalizedTerm) > 0.75);
    }

    private double lcsSimilarity(String first, String second) {
        int[] firstCodePoints = first.codePoints().toArray();
        int[] secondCodePoints = second.codePoints().toArray();
        int[][] lengths = new int[firstCodePoints.length + 1][secondCodePoints.length + 1];
        for (int firstIndex = 1; firstIndex <= firstCodePoints.length; firstIndex++) {
            for (int secondIndex = 1; secondIndex <= secondCodePoints.length; secondIndex++) {
                if (firstCodePoints[firstIndex - 1] == secondCodePoints[secondIndex - 1]) {
                    lengths[firstIndex][secondIndex] =
                            lengths[firstIndex - 1][secondIndex - 1] + 1;
                } else {
                    lengths[firstIndex][secondIndex] = Math.max(
                            lengths[firstIndex - 1][secondIndex],
                            lengths[firstIndex][secondIndex - 1]);
                }
            }
        }
        int longestLength = Math.max(firstCodePoints.length, secondCodePoints.length);
        return longestLength == 0 ? 1.0 : (double) lengths[firstCodePoints.length][secondCodePoints.length]
                / longestLength;
    }

    private String normalize(String value) {
        return value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
