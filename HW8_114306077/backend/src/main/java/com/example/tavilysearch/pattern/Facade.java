package com.example.tavilysearch.pattern;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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

@Component
public class Facade {

    private static final Logger logger = LoggerFactory.getLogger(Facade.class);
    private static Facade instance;

    private HTMLHandler htmlHandler;
    private KeywordMapper keywordMapper;
    private Tree strategyTree;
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

    public synchronized List<Node> executeStrategySearch(String rawQuery, String afterDate) {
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
        String expandedQuery = keywords.stream()
                .map(Keyword::getName)
                .reduce((first, second) -> first + " OR " + second)
                .orElse(query);

        Node virtualRoot = new Node("Strategy search", "");
        strategyTree = new Tree(virtualRoot);
        List<SearchResult> results = htmlHandler.search(expandedQuery, normalizedAfterDate);
        for (SearchResult result : results) {
            String pageHtml = retrieveHtml(result.url(), result.title(), result.content());
            if (pageHtml == null) {
                continue;
            }

            Node resultNode = createNode(
                    result.title(), result.url(), pageHtml, keywords, normalizedAfterDate);
            virtualRoot.getChildren().add(resultNode);
            addSubLinks(resultNode, pageHtml, keywords, normalizedAfterDate);
        }

        virtualRoot.calculateSum();
        List<Node> ranked = strategyTree.rank();
        searchCache.put(cacheKey, ranked);
        return ranked;
    }

    private static synchronized void registerInstance(Facade facade) {
        instance = facade;
    }

    private List<Keyword> createWeightedKeywords(String query) {
        Map<String, Keyword> weightedKeywords = new LinkedHashMap<>();
        weightedKeywords.put(normalize(query), new Keyword(query, 2.0, 0, 0));
        for (String mappedKeyword : keywordMapper.getMappedKeywords(query)) {
            if (mappedKeyword != null && !mappedKeyword.isBlank()) {
                weightedKeywords.putIfAbsent(
                        normalize(mappedKeyword),
                        new Keyword(mappedKeyword, 1.0, 0, 0));
            }
        }
        return new ArrayList<>(weightedKeywords.values());
    }

    private Node createNode(
            String name,
            String url,
            String html,
            List<Keyword> keywords,
            String afterDate) {
        Node node = new Node(name, url);
        List<Keyword> nodeKeywords = keywords.stream()
                .map(keyword -> new Keyword(keyword.getName(), keyword.getWeight(), 0, 0))
                .toList();
        node.setKeywords(new ArrayList<>(nodeKeywords));
        htmlHandler.countKeywords(html, node.getKeywords());
        HTMLHandler.PageScore pageScore = htmlHandler.analyzePageScore(html, afterDate);
        node.setStrategyCategoryBonus(pageScore.strategyCategoryBonus());
        node.setCommercialPenalty(pageScore.commercialPenalty());
        node.setTimeMultiplier(pageScore.timeMultiplier());
        return node;
    }

    private void addSubLinks(
            Node parent,
            String parentHtml,
            List<Keyword> keywords,
            String afterDate) {
        for (String childUrl : htmlHandler.getSubLinks(parentHtml, parent.getUrl())) {
            String childHtml = retrieveHtml(childUrl, null, null);
            if (childHtml == null) {
                continue;
            }
            String childTitle = Jsoup.parse(childHtml).title();
            if (childTitle.isBlank()) {
                childTitle = childUrl;
            }
            parent.getChildren().add(
                    createNode(childTitle, childUrl, childHtml, keywords, afterDate));
        }
    }

    private String retrieveHtml(String url, String fallbackTitle, String fallbackContent) {
        try {
            String html = htmlHandler.getHTML(url);
            if (fallbackTitle != null) {
                Document document = Jsoup.parse(html);
                if (document.title().isBlank()) {
                    document.title(fallbackTitle);
                    return document.outerHtml();
                }
            }
            return html;
        } catch (IllegalStateException exception) {
            if (fallbackContent != null && !fallbackContent.isBlank()) {
                logger.warn("Using the Tavily search summary for {}", url, exception);
                return summaryAsHtml(fallbackTitle, fallbackContent);
            }
            logger.warn("Skipping page because neither HTML nor a Tavily summary was available: {}",
                    url, exception);
            return null;
        } catch (IllegalArgumentException exception) {
            logger.warn("Skipping page with an invalid URL: {}", url, exception);
            return null;
        }
    }

    private String summaryAsHtml(String title, String content) {
        Document document = Document.createShell("");
        document.title(title == null ? "" : title);
        document.body().text(content);
        return document.outerHtml();
    }

    private String normalize(String keyword) {
        return keyword.toLowerCase(Locale.ROOT);
    }
}
