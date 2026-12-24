package com.example.tavilysearch.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.example.tavilysearch.datastructure.Node;
import com.example.tavilysearch.service.HTMLHandler;
import com.example.tavilysearch.service.KeywordMapper;
import com.example.tavilysearch.service.TavilySearchService;

class FacadeTest {

    @Test
    void scoresUnknownQueriesWithRawTokensAndGameTerms() {
        String url = "https://example.com/guide";
        String html = """
                <html><head><title>荒野亂鬥攻略</title></head>
                <body>牛肉麵相關的荒野亂鬥改版攻略資料。</body></html>
                """;
        HTMLHandler htmlHandler = spy(new HTMLHandler(mock(TavilySearchService.class)));
        doReturn(List.of(new TavilySearchService.SearchResult(
                "荒野亂鬥攻略", url, "牛肉麵相關的荒野亂鬥改版攻略資料。")))
                .when(htmlHandler).search("牛肉麵", "");
        doReturn(html).when(htmlHandler).getHTML(url);

        List<Node> results = new Facade(htmlHandler, new KeywordMapper())
                .executeStrategySearch("牛肉麵", null);

        assertEquals(1, results.size());
        assertTrue(results.get(0).getSum() > 0.0);
        assertEquals(1.0, results.get(0).getTargetEntityMultiplier());
        assertTrue(results.get(0).getKeywords().stream()
                .anyMatch(keyword -> keyword.getName().equals("肉麵")
                        && keyword.getWeight() == 2.5));
        assertTrue(results.get(0).getKeywords().stream()
                .anyMatch(keyword -> keyword.getName().equals("改版")));
    }

    @Test
    void locksKnownBrawlerSearchesToPagesMentioningTheTarget() {
        String unrelatedUrl = "https://brawlify.com/";
        String targetUrl = "https://example.com/sandy-guide";
        String unrelatedHtml = """
                <html><head><title>Brawl Stars</title></head>
                <body>%s</body></html>
                """.formatted("荒野亂鬥攻略造型改版極限威能星徽 ".repeat(20));
        String targetHtml = """
                <html><head><title>Sandy Guide</title></head>
                <body>%s</body></html>
                """.formatted("Sandy guide for Brawl Stars. ".repeat(8));
        HTMLHandler htmlHandler = spy(new HTMLHandler(mock(TavilySearchService.class)));
        doReturn(List.of(
                new TavilySearchService.SearchResult(
                        "Brawl Stars", unrelatedUrl, "荒野亂鬥攻略"),
                new TavilySearchService.SearchResult(
                        "Sandy Guide", targetUrl, "Sandy guide")))
                .when(htmlHandler).search("沙迪 Sandy 莎迪", "");
        doReturn(unrelatedHtml).when(htmlHandler).getHTML(unrelatedUrl);
        doReturn(targetHtml).when(htmlHandler).getHTML(targetUrl);

        List<Node> ranked = new Facade(htmlHandler, new KeywordMapper())
                .executeStrategySearch("沙迪", null);

        assertEquals(targetUrl, ranked.get(0).getUrl());
        assertEquals(1.0, ranked.get(0).getTargetEntityMultiplier());
        assertEquals(0.1, ranked.get(1).getTargetEntityMultiplier());
    }

    @Test
    void buildsAndRanksWeightedSearchTreeAndRegistersSingleton() {
        String parentUrl = "https://brawlify.com/guide/gem-grab";
        String childUrl = "https://brawlify.com/guide/gem-grab-map";
        String parentHtml = """
                <html><head><title>寶石</title></head>
                <body>Gem Grab Gems <a href="/guide/gem-grab-map">Map guide</a></body></html>
                """;
        String childHtml = """
                <html><head><title>Gem Grab</title></head><body>Gems</body></html>
                """;
        HTMLHandler htmlHandler = spy(new HTMLHandler(mock(TavilySearchService.class)));
        doReturn(List.of(new TavilySearchService.SearchResult(
                "Gem Grab strategy", parentUrl, "Gem Grab Gems")))
                .when(htmlHandler).search(anyString(), eq("2026-01-01"));
        doReturn(parentHtml).when(htmlHandler).getHTML(parentUrl);
        doReturn(childHtml).when(htmlHandler).getHTML(childUrl);

        Facade facade = new Facade(htmlHandler, new KeywordMapper());
        List<Node> ranked = facade.executeStrategySearch("寶石", "2026-01-01");

        assertSame(facade, Facade.getInstance());
        assertEquals(2, ranked.size());
        assertEquals(parentUrl, ranked.get(0).getUrl());
        assertEquals(childUrl, ranked.get(0).getChildren().get(0).getUrl());
        assertTrue(ranked.get(0).getSum() > ranked.get(1).getSum());
        assertEquals(2.0, ranked.get(0).getKeywords().stream()
                .filter(keyword -> keyword.getName().equals("寶石"))
                .findFirst().orElseThrow().getWeight());
        assertEquals(1.0, ranked.get(0).getKeywords().stream()
                .filter(keyword -> keyword.getName().equals("Gem Grab"))
                .findFirst().orElseThrow().getWeight());

        ArgumentCaptor<String> expandedQuery = ArgumentCaptor.forClass(String.class);
        verify(htmlHandler).search(expandedQuery.capture(), eq("2026-01-01"));
        assertTrue(expandedQuery.getValue().contains("寶石"));
        assertTrue(expandedQuery.getValue().contains("Gem Grab"));
    }

    @Test
    void searchKeywordCommandUsesRegisteredFacadeSingleton() {
        HTMLHandler htmlHandler = mock(HTMLHandler.class);
        doReturn(List.of()).when(htmlHandler).search(anyString(), isNull());
        new Facade(htmlHandler, new KeywordMapper());

        List<Node> result = new SearchKeywordCommand("Shelly", null).execute();

        assertTrue(result.isEmpty());
    }

    @Test
    void deduplicatesSharedSubLinksAndSkipsUnreachableChildPages() {
        String parentA = "https://brawlify.com/guide/a";
        String parentB = "https://brawlify.com/guide/b";
        String sharedChild = "https://brawlify.com/guide/shared";
        String brokenChild = "https://brawlify.com/guide/broken";
        String htmlA = """
                <html><head><title>Shelly A</title></head>
                <body>Shelly guide A <a href="/guide/shared">Shared</a>
                <a href="/guide/broken">Broken</a></body></html>
                """;
        String htmlB = """
                <html><head><title>Shelly B</title></head>
                <body>Shelly guide B <a href="/guide/shared">Shared</a></body></html>
                """;
        String sharedHtml = "<html><head><title>Shared</title></head><body>Shelly tips</body></html>";

        HTMLHandler htmlHandler = spy(new HTMLHandler(mock(TavilySearchService.class)));
        doReturn(List.of(
                new TavilySearchService.SearchResult("Shelly A", parentA, "Shelly guide A"),
                new TavilySearchService.SearchResult("Shelly B", parentB, "Shelly guide B")))
                .when(htmlHandler).search(anyString(), eq(""));
        doReturn(htmlA).when(htmlHandler).getHTML(parentA);
        doReturn(htmlB).when(htmlHandler).getHTML(parentB);
        doReturn(sharedHtml).when(htmlHandler).getHTML(sharedChild);
        doThrow(new IllegalStateException("timeout")).when(htmlHandler).getHTML(brokenChild);

        List<Node> ranked = new Facade(htmlHandler, new KeywordMapper())
                .executeStrategySearch("Shelly", null);

        assertEquals(3, ranked.size());
        verify(htmlHandler, times(1)).getHTML(sharedChild);
        List<Node> parentNodes = ranked.stream()
                .filter(node -> node.getUrl().equals(parentA) || node.getUrl().equals(parentB))
                .toList();
        assertEquals(2, parentNodes.size());
        for (Node node : parentNodes) {
            assertEquals(1, node.getChildren().size());
            assertEquals(sharedChild, node.getChildren().get(0).getUrl());
        }
    }
}
