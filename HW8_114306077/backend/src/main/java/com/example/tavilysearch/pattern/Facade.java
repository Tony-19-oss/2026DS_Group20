package com.example.tavilysearch.pattern;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.example.tavilysearch.datastructure.Node;
import com.example.tavilysearch.datastructure.Tree;
import com.example.tavilysearch.model.Keyword;
import com.example.tavilysearch.service.HTMLHandler;
import com.example.tavilysearch.service.KeywordMapper;
import com.example.tavilysearch.service.TavilySearchService.SearchResult;
import com.example.tavilysearch.util.TargetEntityMatcher;

@Component
public class Facade {

    private static final Logger logger = LoggerFactory.getLogger(Facade.class);
    private static final Pattern QUERY_TOKEN = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final List<String> GENERAL_GAME_TERMS = List.of(
            "荒野亂鬥", "Brawl Stars", "攻略", "造型", "改版", "極限威能", "星徽");
    private static final ExecutorService FETCH_EXECUTOR = Executors.newFixedThreadPool(
            12,
            runnable -> {
                Thread thread = new Thread(runnable, "page-fetch-worker");
                thread.setDaemon(true);
                return thread;
            });
    private static Facade instance;

    private HTMLHandler htmlHandler;
    private KeywordMapper keywordMapper;
    private final Map<String, List<Node>> searchCache = new ConcurrentHashMap<>();

    public Facade(HTMLHandler htmlHandler, KeywordMapper keywordMapper) {
        this.htmlHandler = htmlHandler;
        this.keywordMapper = keywordMapper;
        registerInstance(this);
    }

    public static synchronized Facade getInstance() {
        if (instance == null) {
            throw new IllegalStateException("Facade is unavailable before the Spring context starts");
        }
        return instance;
    }

    public List<Node> executeStrategySearch(String rawQuery, String afterDate) {
        if (rawQuery == null || rawQuery.isBlank()) {
            throw new IllegalArgumentException("Search query must not be blank");
        }

        String query = rawQuery.trim();
        String normalizedAfterDate = afterDate == null || afterDate.isBlank()
                ? ""
                : afterDate.trim();
        String cacheKey = query.toLowerCase(Locale.ROOT) + "|" + normalizedAfterDate;
        List<Node> cached = searchCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        List<Keyword> keywords = createWeightedKeywords(query);
        List<String> targetTerms = KeywordMapper.getTargetTerms(query);
        String expandedQuery = keywordMapper.getMappedKeywords(query).stream()
                .distinct()
                .reduce((first, second) -> first + " " + second)
                .orElse(query);

        Node virtualRoot = new Node("Strategy search", "");
        Tree strategyTree = new Tree(virtualRoot);
        List<SearchResult> results = htmlHandler.search(expandedQuery, normalizedAfterDate);

        // Phase 1: 平行抓取所有搜尋結果主頁面
        List<CompletableFuture<String>> pageFutures = results.stream()
                .map(result -> CompletableFuture.supplyAsync(
                        () -> retrieveHtml(result.url(), result.title(), result.content()),
                        FETCH_EXECUTOR))
                .toList();

        List<FetchedPage> fetchedPages = new ArrayList<>();
        Map<String, CompletableFuture<String>> childFutures = new LinkedHashMap<>();
        for (int index = 0; index < results.size(); index++) {
            SearchResult result = results.get(index);
            String pageHtml = pageFutures.get(index).join();
            if (pageHtml == null) {
                continue;
            }
            List<String> subLinks = htmlHandler.getSubLinks(pageHtml, result.url());
            fetchedPages.add(new FetchedPage(result, pageHtml, subLinks));
            for (String childUrl : subLinks) {
                childFutures.computeIfAbsent(
                        childUrl,
                        url -> CompletableFuture.supplyAsync(
                                () -> retrieveHtml(url, null, null),
                                FETCH_EXECUTOR));
            }
        }

        // Phase 2: 平行抓取所有不重複的子連結（避免重複爬與執行緒池死鎖）
        Map<String, String> childHtmlByUrl = new LinkedHashMap<>();
        for (Map.Entry<String, CompletableFuture<String>> entry : childFutures.entrySet()) {
            String childHtml = entry.getValue().join();
            if (childHtml != null) {
                childHtmlByUrl.put(entry.getKey(), childHtml);
            }
        }

        // Phase 3: 依原本順序組裝樹並評分
        for (FetchedPage page : fetchedPages) {
            Node resultNode = createNode(
                    page.result().title(),
                    page.result().url(),
                    page.html(),
                    page.result().content(),
                    keywords,
                    targetTerms,
                    normalizedAfterDate);
            virtualRoot.getChildren().add(resultNode);
            for (String childUrl : page.subLinks()) {
                String childHtml = childHtmlByUrl.get(childUrl);
                if (childHtml == null) {
                    continue;
                }
                String childTitle = Jsoup.parse(childHtml).title();
                if (childTitle.isBlank()) {
                    childTitle = childUrl;
                }
                resultNode.getChildren().add(
                        createNode(
                                childTitle,
                                childUrl,
                                childHtml,
                                null,
                                keywords,
                                targetTerms,
                                normalizedAfterDate));
            }
        }

        virtualRoot.calculateSum();
        List<Node> ranked = strategyTree.rankTopK(10);
        searchCache.put(cacheKey, ranked);
        return ranked;
    }

    private record FetchedPage(SearchResult result, String html, List<String> subLinks) {
    }

    private static synchronized void registerInstance(Facade facade) {
        instance = facade;
    }

    private List<Keyword> createWeightedKeywords(String query) {
        Map<String, Keyword> weightedKeywords = new LinkedHashMap<>();
        boolean knownKeyword = keywordMapper.hasKnownKeyword(query);
        double queryWeight = knownKeyword ? 2.0 : 2.5;
        addKeyword(weightedKeywords, query, queryWeight);
        if (!knownKeyword) {
            Matcher matcher = QUERY_TOKEN.matcher(query);
            while (matcher.find()) {
                String token = matcher.group();
                addKeyword(weightedKeywords, token, 2.5);
                addChineseBigrams(weightedKeywords, token);
            }
        } else {
            for (String mappedKeyword : keywordMapper.getMappedKeywords(query)) {
                addKeyword(weightedKeywords, mappedKeyword, 1.0);
            }
        }
        for (String term : GENERAL_GAME_TERMS) {
            addKeyword(weightedKeywords, term, 1.0);
        }
        return new ArrayList<>(weightedKeywords.values());
    }

    public boolean isKnownKeyword(String query) {
        return keywordMapper.hasKnownKeyword(query);
    }

    private void addKeyword(Map<String, Keyword> keywords, String name, double weight) {
        if (name != null && !name.isBlank()) {
            keywords.putIfAbsent(
                    normalize(name),
                    new Keyword(name.trim(), weight, 0, 0));
        }
    }

    private void addChineseBigrams(Map<String, Keyword> keywords, String token) {
        if (token.codePoints().noneMatch(
                codePoint -> Character.UnicodeScript.of(codePoint)
                        == Character.UnicodeScript.HAN)) {
            return;
        }
        int[] codePoints = token.codePoints().toArray();
        if (codePoints.length < 3) {
            return;
        }
        for (int index = 0; index < codePoints.length - 1; index++) {
            addKeyword(
                    keywords,
                    new String(codePoints, index, 2),
                    2.5);
        }
    }

    private Node createNode(
            String name,
            String url,
            String html,
            String summary,
            List<Keyword> keywords,
            List<String> targetTerms,
            String afterDate) {
        Node node = new Node(name, url);
        List<Keyword> nodeKeywords = keywords.stream()
                .map(keyword -> new Keyword(keyword.getName(), keyword.getWeight(), 0, 0))
                .toList();
        node.setKeywords(new ArrayList<>(nodeKeywords));
        htmlHandler.countKeywords(html, node.getKeywords());
        HTMLHandler.PageScore pageScore =
                htmlHandler.analyzePageScore(html, afterDate, url);
        node.setStrategyCategoryBonus(pageScore.strategyCategoryBonus());
        node.setCommercialPenalty(pageScore.commercialPenalty());
        node.setSeasonRelevanceBonus(pageScore.seasonRelevanceBonus());
        node.setTimeMultiplier(pageScore.timeMultiplier());
        node.setSnippetFallbackMultiplier(pageScore.snippetFallbackMultiplier());
        node.setDomainAuthorityMultiplier(pageScore.domainAuthorityMultiplier());
        node.setLanguageAffinityMultiplier(pageScore.languageAffinityMultiplier());
        node.setContentQualityMultiplier(pageScore.contentQualityMultiplier());
        int targetCount = TargetEntityMatcher.countPageOccurrences(html, summary, targetTerms);
        node.setTargetEntityMultiplier(targetCount == 0 ? 0.1 : 1.0);
        if (TargetEntityMatcher.titleContainsTarget(html, targetTerms)) {
            node.setTargetTitleBonus(30.0);
        }
        return node;
    }

    private String retrieveHtml(String url, String fallbackTitle, String fallbackContent) {
        try {
            String html = htmlHandler.getHTML(url);
            Document document = Jsoup.parse(html);
            String text = document.body() == null ? "" : document.body().text();
            if (text.length() < 80) {
                String fallbackText = String.join(" ",
                        fallbackTitle == null ? "" : fallbackTitle,
                        fallbackContent == null ? "" : fallbackContent).trim();
                if (!fallbackText.isBlank()) {
                    if (document.body() == null) {
                        document.appendElement("body");
                    }
                    document.body().appendText(" " + fallbackText);
                    document.head().appendElement("meta")
                            .attr("name", "brawl-snippet-fallback")
                            .attr("content", "true");
                    html = document.outerHtml();
                }
            }
            if (fallbackTitle != null) {
                if (document.title().isBlank()) {
                    document.title(fallbackTitle);
                    return document.outerHtml();
                }
            }
            return html;
        } catch (RuntimeException exception) {
            if (fallbackTitle == null && fallbackContent == null) {
                logger.warn("Skipping unreachable sub-link {}", url, exception);
                return null;
            }
            logger.warn("Using the search result snippet for {}", url, exception);
            return summaryAsHtml(fallbackTitle, fallbackContent);
        }
    }

    private String summaryAsHtml(String title, String content) {
        Document document = Document.createShell("");
        document.title(title == null ? "" : title);
        document.body().text(content == null || content.isBlank()
                ? (title == null ? "" : title)
                : content);
        document.head().appendElement("meta")
                .attr("name", "brawl-snippet-fallback")
                .attr("content", "true");
        return document.outerHtml();
    }

    private String normalize(String keyword) {
        return keyword.toLowerCase(Locale.ROOT);
    }
}
