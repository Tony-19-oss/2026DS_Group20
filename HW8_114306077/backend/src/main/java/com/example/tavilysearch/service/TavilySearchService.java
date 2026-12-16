package com.example.tavilysearch.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import com.example.tavilysearch.util.ExactSeasonFilterUtil;

@Service
public class TavilySearchService {

    private static final Logger logger = LoggerFactory.getLogger(TavilySearchService.class);
    private static final String SEARCH_URL = "https://api.tavily.com/search";
    private static final Map<String, List<String>> KEYWORD_MAPPINGS = new HashMap<>();

    static {
        KEYWORD_MAPPINGS.put("雪莉", List.of("Shelly"));
        KEYWORD_MAPPINGS.put("shelly", List.of("雪莉"));
        KEYWORD_MAPPINGS.put("寶石爭霸戰", List.of("Gem Grab"));
        KEYWORD_MAPPINGS.put("gem grab", List.of("寶石爭霸戰", "Gems"));
        KEYWORD_MAPPINGS.put("荒野亂鬥", List.of("Brawl Stars"));
        KEYWORD_MAPPINGS.put("brawl stars", List.of("荒野亂鬥"));
    }

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${tavily.enabled:false}")
    private boolean enabled;

    @Value("${tavily.api-key:}")
    private String apiKey;

    public List<SearchResult> search(String query) {
        if (!enabled || apiKey == null || apiKey.isBlank()) {
            throw new SearchException(
                    "搜尋服務尚未設定。請設定 TAVILY_ENABLED=true 與 TAVILY_API_KEY 後重新啟動。");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        SearchRequest body = new SearchRequest(apiKey, buildSearchQuery(query), 10);
        HttpEntity<SearchRequest> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<TavilyResponse> response = restTemplate.exchange(
                    SEARCH_URL,
                    HttpMethod.POST,
                    request,
                    new ParameterizedTypeReference<>() {
                    });
            TavilyResponse responseBody = response.getBody();
            return responseBody == null || responseBody.results() == null
                    ? List.of()
                    : rankResults(query, responseBody.results().stream()
                            .filter(result -> result != null)
                            .filter(result -> result.title() != null && !result.title().isBlank())
                            .filter(result -> result.url() != null && !result.url().isBlank())
                            .toList());
        } catch (RestClientException exception) {
            logger.error("Tavily search request failed", exception);
            throw new SearchException("目前無法連線到搜尋服務，請稍後再試。", exception);
        }
    }

    public List<SearchResult> search(String query, String afterDate) {
        return search(appendSeasonFilters(query, afterDate));
    }

    static String buildSearchQuery(String query) {
        Set<String> terms = new LinkedHashSet<>();
        terms.add("荒野亂鬥");
        terms.add("Brawl Stars");
        String queryWithoutSeasonFilters = query == null
                ? ""
                : query.replaceAll(
                        "(?i)(?:^|\\s)(?:after|before):\\d{4}-\\d{2}-\\d{2}",
                        "").trim();
        terms.addAll(getMappedTerms(queryWithoutSeasonFilters));
        String baseQuery = String.join(" ", terms);
        java.util.regex.Matcher afterMatcher = java.util.regex.Pattern
                .compile("(?i)(^|\\s)after:\\d{4}-\\d{2}-\\d{2}(?=\\s|$)")
                .matcher(query == null ? "" : query);
        java.util.regex.Matcher beforeMatcher = java.util.regex.Pattern
                .compile("(?i)(^|\\s)before:\\d{4}-\\d{2}-\\d{2}(?=\\s|$)")
                .matcher(query == null ? "" : query);
        StringBuilder seasonFilters = new StringBuilder();
        if (afterMatcher.find()) {
            seasonFilters.append(' ').append(afterMatcher.group().trim());
        }
        if (beforeMatcher.find()) {
            seasonFilters.append(' ').append(beforeMatcher.group().trim());
        }
        return baseQuery + seasonFilters;
    }

    private static String appendSeasonFilters(String query, String afterDate) {
        if (afterDate == null || afterDate.isBlank()) {
            return query;
        }
        java.time.LocalDate startDate = java.time.LocalDate.parse(afterDate.trim());
        StringBuilder filtered = new StringBuilder(query == null ? "" : query.trim());
        if (!filtered.isEmpty()) {
            filtered.append(' ');
        }
        filtered.append("after:").append(afterDate.trim());
        java.time.LocalDate nextSeasonDate =
                ExactSeasonFilterUtil.getNextSeasonDate(startDate);
        if (nextSeasonDate != null) {
            filtered.append(" before:").append(nextSeasonDate);
        }
        return filtered.toString();
    }

    static List<SearchResult> rankResults(String query, List<SearchResult> results) {
        List<String> searchTerms = getMappedTerms(query);
        return results.stream()
                .sorted((left, right) -> Integer.compare(
                        calculateScore(right, searchTerms),
                        calculateScore(left, searchTerms)))
                .toList();
    }

    private static List<String> getMappedTerms(String query) {
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        Set<String> terms = new LinkedHashSet<>();
        terms.add(query.trim());
        KEYWORD_MAPPINGS.forEach((keyword, translations) -> {
            if (normalizedQuery.contains(keyword)) {
                terms.addAll(translations);
            }
        });
        return new ArrayList<>(terms);
    }

    private static int calculateScore(SearchResult result, List<String> searchTerms) {
        String title = result.title().toLowerCase(Locale.ROOT);
        String content = result.content() == null ? "" : result.content().toLowerCase(Locale.ROOT);
        String url = result.url().toLowerCase(Locale.ROOT);
        int score = 0;

        for (String term : searchTerms) {
            String normalizedTerm = term.toLowerCase(Locale.ROOT);
            score += countOccurrences(title, normalizedTerm) * 3;
            score += countOccurrences(content, normalizedTerm);
        }

        score += (countOccurrences(title, "荒野亂鬥")
                + countOccurrences(title, "brawl stars")) * 5;
        score += (countOccurrences(content, "荒野亂鬥")
                + countOccurrences(content, "brawl stars")) * 2;

        if (url.contains("reddit.com/r/brawlstars")
                || url.contains("brawlify.com")
                || (url.contains("forum.gamer.com.tw/") && url.contains("bsn=31885"))) {
            score += 8;
        }
        return score;
    }

    private static int countOccurrences(String text, String term) {
        if (term.isEmpty()) {
            return 0;
        }

        int count = 0;
        int index = 0;
        while ((index = text.indexOf(term, index)) >= 0) {
            count++;
            index += term.length();
        }
        return count;
    }

    private record SearchRequest(String api_key, String query, int max_results) {
    }

    private record TavilyResponse(List<SearchResult> results) {
    }

    public record SearchResult(String title, String url, String content) {
    }
}
