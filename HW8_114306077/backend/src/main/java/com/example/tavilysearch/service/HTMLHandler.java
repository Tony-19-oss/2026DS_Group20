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
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import com.example.tavilysearch.model.Keyword;
import com.example.tavilysearch.service.TavilySearchService.SearchResult;
import com.example.tavilysearch.util.ExactSeasonFilterUtil;

@Service
public class HTMLHandler {

    private static final int TIMEOUT_MILLIS = 5_000;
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
        if (AFTER_FILTER.matcher(trimmedQuery).find()
                && (BEFORE_FILTER.matcher(trimmedQuery).find()
                || ExactSeasonFilterUtil.getNextSeasonDate(startDate) == null)) {
            return trimmedQuery;
        }
        StringBuilder filtered = new StringBuilder(trimmedQuery);
        if (!AFTER_FILTER.matcher(filtered).find()) {
            if (!filtered.isEmpty()) {
                filtered.append(' ');
            }
            filtered.append("after:").append(afterDate.trim());
        }
        LocalDate nextSeasonDate = ExactSeasonFilterUtil.getNextSeasonDate(startDate);
        if (nextSeasonDate != null && !BEFORE_FILTER.matcher(filtered).find()) {
            filtered.append(" before:").append(nextSeasonDate);
        }
        return filtered.toString();
    }

    public List<SearchResult> search(String query, String afterDate) {
        String filteredQuery = applyVersionFilter(query, afterDate);
        List<SearchResult> results = tavilySearchService.search(filteredQuery);
        return results.stream()
                .sorted(Comparator.comparingInt(result -> sourcePriority(result.url())))
                .toList();
    }

    public String getHTML(String url) {
        URI initialUri = parseHttpUri(url);
        try {
            return fetchHtml(initialUri);
        } catch (IOException exception) {
            return getTavilySummary(url, exception);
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
        String body = document.body() == null ? "" : document.body().text();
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
        if (html == null) {
            throw new IllegalArgumentException("html must not be null");
        }
        Document document = Jsoup.parse(html);
        String title = document.title().toLowerCase(Locale.ROOT);
        String body = document.body() == null
                ? ""
                : document.body().text().toLowerCase(Locale.ROOT);
        String searchableText = title + "\n" + body;

        int categoryCount = 0;
        categoryCount += categoryMatched(searchableText, "星徽", "Star Power") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "配件", "Gadget") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "極限威能", "Hypercharge") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "排位", "Ranked") ? 1 : 0;
        categoryCount += categoryMatched(searchableText, "連招", "Combo") ? 1 : 0;

        boolean commercialNoise = categoryMatched(searchableText, "代儲")
                || categoryMatched(searchableText, "帳號")
                || categoryMatched(searchableText, "禮包碼");
        return new PageScore(
                categoryCount * 4.0,
                commercialNoise ? -50.0 : 0.0,
                calculateTimeMultiplier(html, afterDate));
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
        return ExactSeasonFilterUtil.isInSeason(pageDate, afterDate) ? 1.5 : 0.15;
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
            double timeMultiplier) {
        public PageScore(double strategyCategoryBonus, double commercialPenalty) {
            this(strategyCategoryBonus, commercialPenalty, 1.0);
        }
    }

    private String fetchHtml(URI initialUri) throws IOException {
        URI currentUri = initialUri;
        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            ensurePublicAddress(currentUri);
            Connection.Response response = Jsoup.connect(currentUri.toString())
                    .userAgent(USER_AGENT)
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

    private String getTavilySummary(String url, IOException fetchException) {
        try {
            List<SearchResult> results = tavilySearchService.search(url);
            return results.stream()
                    .filter(result -> result.content() != null && !result.content().isBlank())
                    .sorted(Comparator.comparing((SearchResult result) ->
                            !sameUrl(result.url(), url)))
                    .map(SearchResult::content)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "Unable to fetch the page and Tavily returned no summary for " + url,
                            fetchException));
        } catch (SearchException exception) {
            IllegalStateException failure = new IllegalStateException(
                    "Unable to fetch the page and Tavily fallback failed for " + url, exception);
            failure.addSuppressed(fetchException);
            throw failure;
        }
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

    private boolean sameUrl(String first, String second) {
        return first != null && second != null && first.equalsIgnoreCase(second);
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
        String normalizedText = text.toLowerCase(Locale.ROOT);
        String normalizedKeyword = keyword.toLowerCase(Locale.ROOT);
        int count = 0;
        int index = 0;
        while ((index = normalizedText.indexOf(normalizedKeyword, index)) >= 0) {
            count++;
            index += normalizedKeyword.length();
        }
        return count;
    }
}
