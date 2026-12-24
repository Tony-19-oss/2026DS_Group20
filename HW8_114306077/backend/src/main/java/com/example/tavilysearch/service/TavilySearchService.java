package com.example.tavilysearch.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import com.example.tavilysearch.util.ExactSeasonFilterUtil;
import com.example.tavilysearch.util.SearchResultQualityUtil;
import com.example.tavilysearch.util.TargetEntityMatcher;

@Service
public class TavilySearchService {

    private static final Logger logger = LoggerFactory.getLogger(TavilySearchService.class);
    private static final String SEARCH_URL = "https://api.tavily.com/search";
    private static final Map<String, List<String>> KEYWORD_MAPPINGS = new HashMap<>();
    private static final Pattern SEASON_FILTER = Pattern.compile(
            "(?i)(?:^|\\s)(?:after|before):\\d{4}-\\d{2}-\\d{2}(?=\\s|$)");
    private static final Pattern QUOTED_OR_GROUP = Pattern.compile(
            "\\((?:\\s*\"[^\"]+\"\\s+OR\\s*)+\"[^\"]+\"\\)");
    private static final Pattern QUOTED_TERM = Pattern.compile("\"([^\"]+)\"");

    static {
        KEYWORD_MAPPINGS.put("雪莉", List.of("Shelly"));
        KEYWORD_MAPPINGS.put("shelly", List.of("雪莉"));
        KEYWORD_MAPPINGS.put("沙迪", List.of("Sandy"));
        KEYWORD_MAPPINGS.put("sandy", List.of("沙迪"));
        KEYWORD_MAPPINGS.put("寶石爭霸戰", List.of("Gem Grab"));
        KEYWORD_MAPPINGS.put("gem grab", List.of("寶石爭霸戰", "Gems"));
        KEYWORD_MAPPINGS.put("荒野亂鬥", List.of("Brawl Stars"));
        KEYWORD_MAPPINGS.put("brawl stars", List.of("荒野亂鬥"));
    }

    private final RestTemplate restTemplate = createRestTemplate();

    private static RestTemplate createRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        return new RestTemplate(factory);
    }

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
        return search(appendSeasonFilters(appendSeasonThemes(query, afterDate), afterDate));
    }

    public List<SearchResult> searchSupplementary(String query, int maxResults) {
        if (!enabled || apiKey == null || apiKey.isBlank()) {
            throw new SearchException(
                    "搜尋服務尚未設定。請設定 TAVILY_ENABLED=true 與 TAVILY_API_KEY 後重新啟動。");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        SearchRequest body = new SearchRequest(apiKey, query, maxResults);
        HttpEntity<SearchRequest> request = new HttpEntity<>(body, headers);
        try {
            ResponseEntity<TavilyResponse> response = restTemplate.exchange(
                    SEARCH_URL,
                    HttpMethod.POST,
                    request,
                    new ParameterizedTypeReference<>() {});
            TavilyResponse responseBody = response.getBody();
            List<SearchResult> results = responseBody == null || responseBody.results() == null
                    ? List.of()
                    : responseBody.results();
            return rankResults(query, results.stream()
                    .filter(result -> result != null)
                    .filter(result -> result.title() != null && !result.title().isBlank())
                    .filter(result -> result.url() != null && !result.url().isBlank())
                    .limit(maxResults)
                    .toList());
        } catch (RestClientException exception) {
            logger.error("Supplementary Tavily search request failed", exception);
            throw new SearchException("目前無法連線到補充搜尋服務，請稍後再試。", exception);
        }
    }

    static String buildSearchQuery(String query) {
        Set<String> terms = new LinkedHashSet<>();
        terms.add("荒野亂鬥");
        terms.add("Brawl Stars");
        terms.addAll(List.of("攻略", "造型", "改版", "極限威能", "星徽"));
        String queryWithoutSeasonFilters = stripSeasonFilters(query);
        String targetQuery = removeQuotedOrGroups(queryWithoutSeasonFilters);
        List<String> seasonContextGroups = extractQuotedOrGroups(queryWithoutSeasonFilters);
        List<String> entityAliases = KeywordMapper.getEntityAliases(targetQuery);
        if (entityAliases.isEmpty()) {
            for (String mappedTerm : getMappedTerms(queryWithoutSeasonFilters)) {
                if (mappedTerm.equals(targetQuery)) {
                    terms.add(KeywordMapper.quoteTargetQuery(targetQuery));
                } else {
                    terms.add(mappedTerm);
                }
            }
        } else {
            terms.add(KeywordMapper.quoteTargetQuery(targetQuery));
        }
        terms.addAll(seasonContextGroups);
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
        String queryWithoutExistingFilters = (query == null ? "" : query)
                .replaceAll(
                        "(?i)(?:^|\\s)(?:after|before):\\d{4}-\\d{2}-\\d{2}(?=\\s|$)",
                        "")
                .trim()
                .replaceAll("\\s+", " ");
        StringBuilder filtered = new StringBuilder(queryWithoutExistingFilters);
        if (!filtered.isEmpty()) {
            filtered.append(' ');
        }
        filtered.append("after:")
                .append(ExactSeasonFilterUtil.getSeasonSearchStartDate(startDate))
                .append(" before:")
                .append(ExactSeasonFilterUtil.getSeasonSearchEndDate(startDate));
        return filtered.toString();
    }

    private static String appendSeasonThemes(String query, String afterDate) {
        List<String> themes = ExactSeasonFilterUtil.getSeasonThemes(afterDate);
        if (themes.isEmpty()) {
            return query;
        }
        String themeQuery = themes.stream()
                .map(theme -> "\"" + theme + "\"")
                .reduce((first, second) -> first + " OR " + second)
                .orElseThrow();
        return (query == null ? "" : query.trim()) + " (" + themeQuery + ")";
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
        String queryWithoutSeasonFilters = stripSeasonFilters(query);
        String targetQuery = removeQuotedOrGroups(queryWithoutSeasonFilters);
        String normalizedQuery = targetQuery.toLowerCase(Locale.ROOT);
        Set<String> terms = new LinkedHashSet<>();
        terms.add(targetQuery.trim());
        terms.addAll(KeywordMapper.getEntityAliases(targetQuery));
        terms.addAll(List.of("荒野亂鬥", "Brawl Stars", "攻略", "造型", "改版",
                "極限威能", "星徽"));
        KEYWORD_MAPPINGS.forEach((keyword, translations) -> {
            if (normalizedQuery.contains(keyword)) {
                terms.addAll(translations);
            }
        });
        terms.addAll(extractQuotedOrTerms(queryWithoutSeasonFilters));
        return new ArrayList<>(terms);
    }

    private static String stripSeasonFilters(String query) {
        return SEASON_FILTER.matcher(query == null ? "" : query)
                .replaceAll("")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private static String removeQuotedOrGroups(String query) {
        return QUOTED_OR_GROUP.matcher(query)
                .replaceAll(" ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private static List<String> extractQuotedOrTerms(String query) {
        List<String> terms = new ArrayList<>();
        Matcher groupMatcher = QUOTED_OR_GROUP.matcher(query);
        while (groupMatcher.find()) {
            Matcher termMatcher = QUOTED_TERM.matcher(groupMatcher.group());
            while (termMatcher.find()) {
                terms.add(termMatcher.group(1));
            }
        }
        return terms;
    }

    private static List<String> extractQuotedOrGroups(String query) {
        List<String> groups = new ArrayList<>();
        Matcher matcher = QUOTED_OR_GROUP.matcher(query);
        while (matcher.find()) {
            groups.add(matcher.group());
        }
        return groups;
    }

    private static int calculateScore(SearchResult result, List<String> searchTerms) {
        String title = result.title().toLowerCase(Locale.ROOT);
        String content = result.content() == null ? "" : result.content().toLowerCase(Locale.ROOT);
        String url = result.url().toLowerCase(Locale.ROOT);
        List<String> targetTerms = KeywordMapper.getTargetTerms(searchTerms.isEmpty()
                ? ""
                : searchTerms.get(0));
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
            score += 2;
        }
        if (url.contains("forum.gamer.com.tw")) {
            score = (int) (score * 1.25);
        } else if (url.contains("brawlify.com")
                || url.contains("brawltimeninja.com")) {
            score = (int) (score * 1.2);
        } else if (url.contains("brawlstars.fandom.com")) {
            score = (int) (score * 1.2);
        } else if (url.contains("reddit.com/r/brawlstars")) {
            score = (int) (score * 1.15);
        }
        if (containsTraditionalChineseTitle(result.title())) {
            score = (int) (score * 1.15);
        }
        boolean relevantTarget = TargetEntityMatcher.containsRelevantTarget(
                title, content, targetTerms);
        score += relevantTarget && TargetEntityMatcher.containsTarget(title, targetTerms)
                ? 30
                : 0;
        if (!relevantTarget) {
            score = (int) (score * 0.1);
        }
        if (SearchResultQualityUtil.isAggregatePage(result.title(), result.url())) {
            score = (int) (score * 0.45);
        }
        return score;
    }

    private static final String SIMPLIFIED_INDICATORS =
            "国体战装级号点击线阵选这个来为发经说关联动乱斗";

    private static boolean containsTraditionalChineseTitle(String title) {
        if (title == null || title.isBlank()) {
            return false;
        }
        boolean hasHan = title.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN);
        if (!hasHan) {
            return false;
        }
        for (int index = 0; index < title.length(); index++) {
            if (SIMPLIFIED_INDICATORS.indexOf(title.charAt(index)) >= 0) {
                return false;
            }
        }
        return true;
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
