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

        try {
            LocalDate.parse(afterDate.trim());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("afterDate must use YYYY-MM-DD format", exception);
        }
        if (AFTER_FILTER.matcher(trimmedQuery).find()) {
            return trimmedQuery;
        }
        return trimmedQuery.isEmpty()
                ? "after:" + afterDate.trim()
                : trimmedQuery + " after:" + afterDate.trim();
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
