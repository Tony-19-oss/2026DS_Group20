package com.example.tavilysearch.service;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.tavilysearch.model.Keyword;
import com.example.tavilysearch.service.TavilySearchService.SearchResult;
import com.example.tavilysearch.util.ExactSeasonFilterUtil;
import com.example.tavilysearch.util.SearchResultQualityUtil;
import com.example.tavilysearch.util.TargetEntityMatcher;

@Service
public class HTMLHandler {

    private static final Logger logger = LoggerFactory.getLogger(HTMLHandler.class);
    private static final int TIMEOUT_MILLIS = 3_000;
    private static final ExecutorService SEARCH_EXECUTOR = Executors.newFixedThreadPool(
            4,
            runnable -> {
                Thread thread = new Thread(runnable, "tavily-search-worker");
                thread.setDaemon(true);
                return thread;
            });
    private static final String CHROME_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                    + "AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/131.0.0.0 Safari/537.36";
    private static final int MAX_RESPONSE_BYTES = 1_000_000;
    private static final int MAX_REDIRECTS = 5;
    private static final int MAX_SUB_LINKS = 3;
    private static final String USER_AGENT =
            "Mozilla/5.0 (compatible; BrawlStarsStrategySearch/1.0)";
    private static final Pattern AFTER_FILTER = Pattern.compile(
            "(?i)(?:^|\\s)after:\\d{4}-\\d{2}-\\d{2}(?=\\s|$)");
    private static final Pattern BEFORE_FILTER = Pattern.compile(
            "(?i)(?:^|\\s)before:\\d{4}-\\d{2}-\\d{2}(?=\\s|$)");
    private static final Pattern ISO_DATE = Pattern.compile(
            "(?<!\\d)(\\d{4})-(\\d{2})-(\\d{2})(?!\\d)");
    private static final Pattern CHINESE_DATE = Pattern.compile(
            "(\\d{4})年(\\d{1,2})月(\\d{1,2})日");
    private static final List<String> PRIORITY_SOURCES = List.of(
            "forum.gamer.com.tw",
            "reddit.com",
            "brawlify.com");
    private static final List<String> RELATED_DOMAINS = List.of(
            "gamer.com.tw",
            "reddit.com",
            "brawlify.com");

    private final TavilySearchService tavilySearchService;

    public HTMLHandler(TavilySearchService tavilySearchService) {
        this.tavilySearchService = tavilySearchService;
    }

    public String applyVersionFilter(String query, String afterDate) {
        if (query == null) {
            throw new IllegalArgumentException("query must not be null");
        }
        String trimmedQuery = query.trim();
        if (afterDate == null || afterDate.isBlank()) {
            return trimmedQuery;
        }

        LocalDate startDate;
        try {
            startDate = LocalDate.parse(afterDate.trim());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("afterDate must use YYYY-MM-DD format", exception);
        }
        if (!ExactSeasonFilterUtil.isSeasonStart(startDate)) {
            throw new IllegalArgumentException("afterDate must be a valid season start date");
        }
        String queryWithoutExistingFilters = BEFORE_FILTER.matcher(
                AFTER_FILTER.matcher(trimmedQuery).replaceAll(""))
                .replaceAll("")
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

    public List<SearchResult> search(String query, String afterDate) {
        String themedQuery = appendSeasonThemes(query, afterDate);
        String filteredQuery = applyVersionFilter(themedQuery, afterDate);
        String supplementaryQuery = buildSupplementaryQuery(query, afterDate);

        CompletableFuture<List<SearchResult>> primaryFuture = CompletableFuture.supplyAsync(
                () -> tavilySearchService.search(filteredQuery),
                SEARCH_EXECUTOR);
        CompletableFuture<List<SearchResult>> supplementaryFuture = CompletableFuture.supplyAsync(
                () -> {
                    try {
                        return tavilySearchService.searchSupplementary(supplementaryQuery, 5);
                    } catch (SearchException exception) {
                        logger.warn(
                                "Supplementary site search failed; continuing with available results",
                                exception);
                        return List.of();
                    }
                },
                SEARCH_EXECUTOR);

        List<SearchResult> results = unwrapFuture(primaryFuture);
        List<SearchResult> supplementaryResults = unwrapFuture(supplementaryFuture);
        LinkedHashMap<String, SearchResult> merged = new LinkedHashMap<>();
        results.forEach(result -> merged.putIfAbsent(normalizeResultUrl(result.url()), result));
        supplementaryResults.forEach(result ->
                merged.putIfAbsent(normalizeResultUrl(result.url()), result));
        if (afterDate != null
                && !afterDate.isBlank()
                && countRelevantBrawlerResults(merged.values(), query) < 3) {
            String withoutBeforeFilter = BEFORE_FILTER.matcher(filteredQuery)
                    .replaceAll("")
                    .trim()
                    .replaceAll("\\s+", " ");
            addFallbackResults(withoutBeforeFilter, "season end-date fallback", merged);
            if (countRelevantBrawlerResults(merged.values(), query) < 3) {
                String yearFallbackQuery = buildYearFallbackQuery(themedQuery, afterDate);
                addFallbackResults(yearFallbackQuery, "season year fallback", merged);
            }
        }
        if (merged.isEmpty()) {
            String fallbackTerms = appendSeasonThemes(
                    "荒野亂鬥 攻略 造型 改版 極限威能 星徽", afterDate);
            String fallbackQuery = afterDate == null || afterDate.isBlank()
                    ? fallbackTerms
                    : buildYearFallbackQuery(fallbackTerms, afterDate);
            List<SearchResult> fallbackResults = tavilySearchService.search(fallbackQuery);
            fallbackResults.forEach(result ->
                    merged.putIfAbsent(normalizeResultUrl(result.url()), result));
        }
        return merged.values().stream()
                .sorted(Comparator.comparingInt(result -> sourcePriority(result.url())))
                .toList();
    }

    private long countRelevantBrawlerResults(
            Iterable<SearchResult> results,
            String query) {
        List<String> targetTerms = KeywordMapper.getEntityAliases(query);
        if (targetTerms.isEmpty()) {
            long count = 0;
            for (SearchResult ignored : results) {
                count++;
            }
            return count;
        }
        long count = 0;
        for (SearchResult result : results) {
            if (!SearchResultQualityUtil.isAggregatePage(result.title(), result.url())
                    && TargetEntityMatcher.containsRelevantTarget(
                            result.title(), result.content(), targetTerms)) {
                count++;
            }
        }
        return count;
    }

    public String buildSupplementaryQuery(String query, String afterDate) {
        String searchTerms = KeywordMapper.quoteTargetQuery(query);
        StringBuilder builder = new StringBuilder("荒野亂鬥 ");
        builder.append(searchTerms);
        appendSeasonThemeQuery(builder, afterDate);
        builder.append(" (site:forum.gamer.com.tw")
                .append(" OR site:brawlstars.fandom.com")
                .append(" OR site:brawlify.com")
                .append(" OR site:reddit.com/r/BrawlStars)");
        if (afterDate != null && !afterDate.isBlank()) {
            LocalDate startDate = LocalDate.parse(afterDate.trim());
            builder.append(" after:")
                    .append(ExactSeasonFilterUtil.getSeasonSearchStartDate(startDate))
                    .append(" before:")
                    .append(ExactSeasonFilterUtil.getSeasonSearchEndDate(startDate));
        }
        return builder.toString();
    }

    private String appendSeasonThemes(String query, String afterDate) {
        List<String> themes = ExactSeasonFilterUtil.getSeasonThemes(afterDate);
        if (themes.isEmpty()) {
            return query == null ? "" : query.trim();
        }
        StringBuilder themedQuery = new StringBuilder(query == null ? "" : query.trim());
        appendSeasonThemeQuery(themedQuery, afterDate);
        return themedQuery.toString().trim();
    }

    private void appendSeasonThemeQuery(StringBuilder query, String afterDate) {
        List<String> themes = ExactSeasonFilterUtil.getSeasonThemes(afterDate);
        if (themes.isEmpty()) {
            return;
        }
        String themeQuery = themes.stream()
                .map(theme -> "\"" + theme + "\"")
                .reduce((first, second) -> first + " OR " + second)
                .orElseThrow();
        if (!query.isEmpty()) {
            query.append(' ');
        }
        query.append('(').append(themeQuery).append(')');
    }

    private String buildYearFallbackQuery(String query, String afterDate) {
        int year = LocalDate.parse(afterDate.trim()).getYear();
        String trimmedQuery = query == null ? "" : query.trim();
        return trimmedQuery + " \"" + year + "\"";
    }

    private void addFallbackResults(
            String query,
            String fallbackDescription,
            LinkedHashMap<String, SearchResult> merged) {
        try {
            tavilySearchService.search(query).forEach(result ->
                    merged.putIfAbsent(normalizeResultUrl(result.url()), result));
        } catch (SearchException exception) {
            logger.warn("{} failed; continuing with available results",
                    fallbackDescription,
                    exception);
        }
    }

    private String normalizeResultUrl(String url) {
        return url == null ? "" : url.trim().toLowerCase(Locale.ROOT);
    }

    private <T> T unwrapFuture(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Search task failed", cause);
        }
    }

    public String getHTML(String url) {
        URI initialUri = parseHttpUri(url);
        try {
            return fetchHtml(initialUri);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to fetch the page: " + url, exception);
        }
    }

    public List<String> getSubLinks(String html, String baseUrl) {
        if (html == null) {
            throw new IllegalArgumentException("html must not be null");
        }
        URI baseUri = parseHttpUri(baseUrl);

        Document document = Jsoup.parse(html, baseUri.toString());
        Set<String> links = new HashSet<>();
        List<String> subLinks = new ArrayList<>();
        for (Element anchor : document.select("a[href]")) {
            String absoluteUrl = anchor.absUrl("href");
            if (absoluteUrl.isBlank()) {
                continue;
            }
            URI linkUri;
            try {
                linkUri = parseHttpUri(absoluteUrl);
            } catch (IllegalArgumentException exception) {
                continue;
            }
            String link = linkUri.toString();
            if (!isRelatedHost(baseUri.getHost(), linkUri.getHost())
                    || samePage(baseUri, linkUri)
                    || !links.add(link)) {
                continue;
            }
            subLinks.add(link);
            if (subLinks.size() == MAX_SUB_LINKS) {
                break;
            }
        }
        return subLinks;
    }

    public void countKeywords(String html, List<Keyword> keywords) {
        if (html == null || keywords == null) {
            throw new IllegalArgumentException("html and keywords must not be null");
        }
        Document document = Jsoup.parse(html);
        String title = document.title();
        String body = extractCleanBodyText(document);
        for (Keyword keyword : keywords) {
            if (keyword != null && keyword.getName() != null && !keyword.getName().isEmpty()) {
                keyword.setTitleCount(countOccurrences(title, keyword.getName()));
                keyword.setBodyCount(countOccurrences(body, keyword.getName()));
            }
        }
    }

    public PageScore analyzePageScore(String html) {
        return analyzePageScore(html, null);
    }

    public PageScore analyzePageScore(String html, String afterDate) {
        return analyzePageScore(html, afterDate, "");
    }

    public PageScore analyzePageScore(String html, String afterDate, String url) {
        if (html == null) {
            throw new IllegalArgumentException("html must not be null");
        }
        Document document = Jsoup.parse(html);
        String title = document.title().toLowerCase(Locale.ROOT);
        String body = extractCleanBodyText(document).toLowerCase(Locale.ROOT);
        String searchableText = title + "\n" + body;

        int categoryCount = 0;
        categoryCount += categoryMatched(searchableText, "星徽", "Star Power") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "配件", "Gadget") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "極限威能", "Hypercharge") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "排位", "Ranked") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "連招", "Combo") ? 1 : 0;

        boolean commercialNoise = categoryMatched(searchableText, "代儲", "代練")
                || categoryMatched(searchableText, "賣帳號", "買帳號", "帳號交易")
                || categoryMatched(searchableText, "禮包碼");
        double seasonRelevanceBonus = calculateSeasonRelevanceBonus(
                searchableText, html, afterDate);
        return new PageScore(
                categoryCount * 4.0,
                commercialNoise ? -50.0 : 0.0,
                calculateTimeMultiplier(html, afterDate),
                isSnippetFallback(html) ? 0.8 : 1.0,
                getDomainAuthorityMultiplier(url),
                containsTraditionalChinese(document.title()) ? 1.15 : 1.0,
                seasonRelevanceBonus,
                SearchResultQualityUtil.isAggregatePage(document.title(), url) ? 0.45 : 1.0);
    }

    public LocalDate extractPageDate(String html) {
        if (html == null || html.isBlank()) {
            return null;
        }
        Document document = Jsoup.parse(html);
        for (Element meta : document.select("meta")) {
            String key = (meta.attr("name") + " " + meta.attr("property"))
                    .toLowerCase(Locale.ROOT);
            if (key.contains("date")
                    || key.contains("published")
                    || key.contains("pubdate")
                    || key.contains("modified")) {
                LocalDate date = parseDateValue(meta.attr("content"));
                if (date == null) {
                    date = parseDateValue(meta.attr("datetime"));
                }
                if (date != null) {
                    return date;
                }
            }
        }
        String bodyPrefix = document.body() == null ? "" : document.body().text();
        if (bodyPrefix.length() > 800) {
            bodyPrefix = bodyPrefix.substring(0, 800);
        }
        return parseDateValue(bodyPrefix);
    }

    public double calculateTimeMultiplier(String html, String afterDate) {
        LocalDate pageDate = extractPageDate(html);
        if (afterDate == null || afterDate.isBlank()) {
            if (pageDate == null) {
                return 0.7;
            }
            return switch (pageDate.getYear()) {
                case 2026 -> 1.3;
                case 2025 -> 1.1;
                case 2024 -> 0.9;
                default -> 0.7;
            };
        }
        if (pageDate == null) {
            return 0.75;
        }
        if (ExactSeasonFilterUtil.isInSeason(pageDate, afterDate)) {
            return 1.0;
        }
        return ExactSeasonFilterUtil.isWithinSeasonSearchWindow(
                pageDate, LocalDate.parse(afterDate.trim()))
                ? 0.85
                : 0.55;
    }

    private double calculateSeasonRelevanceBonus(
            String searchableText,
            String html,
            String afterDate) {
        if (afterDate == null || afterDate.isBlank()) {
            return 0.0;
        }
        double bonus = 0.0;
        LocalDate pageDate = extractPageDate(html);
        if (ExactSeasonFilterUtil.isInSeason(pageDate, afterDate)) {
            bonus += 25.0;
        } else if (ExactSeasonFilterUtil.isWithinSeasonSearchWindow(
                pageDate, LocalDate.parse(afterDate.trim()))) {
            bonus += 8.0;
        }
        if (ExactSeasonFilterUtil.containsSeasonTheme(searchableText, afterDate)) {
            bonus += 15.0;
        }
        return bonus;
    }

    private LocalDate parseDateValue(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        java.util.regex.Matcher isoMatcher = ISO_DATE.matcher(text);
        if (isoMatcher.find()) {
            try {
                return LocalDate.of(
                        Integer.parseInt(isoMatcher.group(1)),
                        Integer.parseInt(isoMatcher.group(2)),
                        Integer.parseInt(isoMatcher.group(3)));
            } catch (RuntimeException ignored) {
                // Try the Chinese date format below.
            }
        }
        java.util.regex.Matcher chineseMatcher = CHINESE_DATE.matcher(text);
        if (chineseMatcher.find()) {
            try {
                return LocalDate.of(
                        Integer.parseInt(chineseMatcher.group(1)),
                        Integer.parseInt(chineseMatcher.group(2)),
                        Integer.parseInt(chineseMatcher.group(3)));
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    public boolean isSnippetFallback(String html) {
        if (html == null) {
            return false;
        }
        Document document = Jsoup.parse(html);
        return "true".equalsIgnoreCase(
                document.select("meta[name=brawl-snippet-fallback]")
                        .attr("content"));
    }

    public double getDomainAuthorityMultiplier(String url) {
        if (url == null) {
            return 1.0;
        }
        String normalized = url.toLowerCase(Locale.ROOT);
        if (normalized.contains("forum.gamer.com.tw")) {
            return 1.25;
        }
        if (normalized.contains("brawlify.com")
                || normalized.contains("brawltimeninja.com")) {
            return 1.2;
        }
        if (normalized.contains("brawlstars.fandom.com")) {
            return 1.2;
        }
        if (normalized.contains("reddit.com/r/brawlstars")) {
            return 1.15;
        }
        return 1.0;
    }

    private static final String SIMPLIFIED_INDICATORS =
            "国体战装级号点击线阵选这个来为发经说关联动乱斗";

    private boolean containsTraditionalChinese(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        boolean hasHan = text.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN);
        if (!hasHan) {
            return false;
        }
        for (int index = 0; index < text.length(); index++) {
            if (SIMPLIFIED_INDICATORS.indexOf(text.charAt(index)) >= 0) {
                return false;
            }
        }
        return true;
    }

    private String extractCleanBodyText(Document document) {
        if (document.body() == null) {
            return "";
        }
        Document cleaned = document.clone();
        cleaned.select("script, style, nav, footer, aside, noscript").remove();
        return cleaned.body() == null ? "" : cleaned.body().text();
    }

    private boolean categoryMatched(String text, String... terms) {
        for (String term : terms) {
            if (countOccurrences(text, term) > 0) {
                return true;
            }
        }
        return false;
    }

    public record PageScore(
            double strategyCategoryBonus,
            double commercialPenalty,
            double timeMultiplier,
            double snippetFallbackMultiplier,
            double domainAuthorityMultiplier,
            double languageAffinityMultiplier,
            double seasonRelevanceBonus,
            double contentQualityMultiplier) {
        public PageScore(double strategyCategoryBonus, double commercialPenalty) {
            this(strategyCategoryBonus, commercialPenalty, 1.0, 1.0, 1.0, 1.0, 0.0, 1.0);
        }
    }

    private String fetchHtml(URI initialUri) throws IOException {
        URI currentUri = initialUri;
        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            ensurePublicAddress(currentUri);
            Connection.Response response = Jsoup.connect(currentUri.toString())
                    .userAgent(CHROME_USER_AGENT)
                    .header("Accept-Language", "zh-TW,zh;q=0.9,en-US;q=0.8,en;q=0.7")
                    .header("Accept",
                            "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .timeout(TIMEOUT_MILLIS)
                    .maxBodySize(MAX_RESPONSE_BYTES)
                    .followRedirects(false)
                    .ignoreHttpErrors(true)
                    .execute();
            int statusCode = response.statusCode();
            if (statusCode >= 300 && statusCode < 400) {
                String location = response.header("Location");
                if (location == null || location.isBlank() || redirectCount == MAX_REDIRECTS) {
                    throw new IOException("The page returned an invalid or excessive redirect");
                }
                currentUri = currentUri.resolve(location);
                parseHttpUri(currentUri.toString());
                continue;
            }
            if (statusCode < 200 || statusCode >= 300) {
                throw new IOException("The page returned HTTP status " + statusCode);
            }
            return response.body();
        }
        throw new IOException("The page exceeded the redirect limit");
    }

    private URI parseHttpUri(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("url must not be blank");
        }
        try {
            return parseHttpUri(URI.create(url));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("url must be a valid HTTP or HTTPS URL", exception);
        }
    }

    private URI parseHttpUri(URI uri) {
        String scheme = uri.getScheme();
        if (scheme == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                || uri.getHost() == null
                || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("Only HTTP(S) URLs with a hostname are allowed");
        }
        return uri;
    }

    private void ensurePublicAddress(URI uri) throws IOException {
        InetAddress[] addresses = InetAddress.getAllByName(uri.getHost());
        for (InetAddress address : addresses) {
            if (isNonPublicAddress(address)) {
                throw new IllegalArgumentException("URLs resolving to non-public addresses are not allowed");
            }
        }
    }

    private boolean isNonPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            int first = Byte.toUnsignedInt(bytes[0]);
            int second = Byte.toUnsignedInt(bytes[1]);
            return first == 0
                    || first == 100 && second >= 64 && second <= 127
                    || first == 192 && second == 0
                    || first == 198 && (second == 18 || second == 19);
        }
        return bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
    }

    private boolean isRelatedHost(String baseHost, String linkHost) {
        String normalizedBase = baseHost.toLowerCase(Locale.ROOT);
        String normalizedLink = linkHost.toLowerCase(Locale.ROOT);
        if (normalizedBase.equals(normalizedLink)) {
            return true;
        }
        return isSameDomain(normalizedBase, normalizedLink)
                || RELATED_DOMAINS.stream().anyMatch(domain -> isSameDomain(domain, normalizedLink));
    }

    private boolean isSameDomain(String domain, String host) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    private boolean samePage(URI first, URI second) {
        return first.getHost().equalsIgnoreCase(second.getHost())
                && first.getPath().equals(second.getPath())
                && Objects.equals(first.getQuery(), second.getQuery());
    }

    private int sourcePriority(String url) {
        if (url == null) {
            return PRIORITY_SOURCES.size();
        }
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException exception) {
            return PRIORITY_SOURCES.size();
        }
        String host = uri.getHost();
        if (host == null) {
            return PRIORITY_SOURCES.size();
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        for (int index = 0; index < PRIORITY_SOURCES.size(); index++) {
            String source = PRIORITY_SOURCES.get(index);
            if (isSameDomain(source, normalizedHost)
                    && (!source.equals("reddit.com")
                            || uri.getPath() != null
                                    && uri.getPath().toLowerCase(Locale.ROOT)
                                            .startsWith("/r/brawlstars"))) {
                return index;
            }
        }
        return PRIORITY_SOURCES.size();
    }

    private int countOccurrences(String text, String keyword) {
        return TargetEntityMatcher.countOccurrences(text, List.of(keyword));
    }
}
