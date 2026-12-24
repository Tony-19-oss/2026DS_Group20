package com.example.tavilysearch.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.mockito.ArgumentCaptor;
import java.util.List;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.example.tavilysearch.model.Keyword;

class HTMLHandlerTest {

    @Test
    void buildsCoreSiteSupplementaryQueryWithSeasonFilters() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));

        String query = handler.buildSupplementaryQuery("雪莉", "2024-09-01");

        assertTrue(query.contains("荒野亂鬥 (\"雪莉\" OR \"Shelly\")"));
        assertTrue(query.contains("site:forum.gamer.com.tw"));
        assertTrue(query.contains("site:brawlstars.fandom.com"));
        assertTrue(query.contains("site:brawlify.com"));
        assertTrue(query.contains("site:reddit.com/r/BrawlStars"));
        assertTrue(query.contains("after:2024-08-02"));
        assertTrue(query.contains("before:2024-10-31"));
    }

    @Test
    void appliesAuthorityAndSnippetFallbackMultipliers() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String html = """
                <html><head>
                  <title>雪莉攻略</title>
                  <meta name="brawl-snippet-fallback" content="true">
                </head><body>雪莉排位配件攻略</body></html>
                """;

        HTMLHandler.PageScore score = handler.analyzePageScore(
                html,
                "2024-09-01",
                "https://forum.gamer.com.tw/bsn=31885");

        assertEquals(0.8, score.snippetFallbackMultiplier());
        assertEquals(1.25, score.domainAuthorityMultiplier());
        assertEquals(1.15, score.languageAffinityMultiplier());
    }

    @Test
    void extractsMetaDateAndAppliesExactSeasonMultiplier() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String html = """
                <html><head>
                  <meta property="article:published_time" content="2024-09-15T10:00:00Z">
                  <title>荒野亂鬥攻略</title>
                </head><body>排位配件連招</body></html>
                """;

        assertEquals(LocalDate.of(2024, 9, 15), handler.extractPageDate(html));
        assertEquals(1.0,
                handler.calculateTimeMultiplier(html, "2024-09-01"));
        assertEquals(0.85,
                handler.calculateTimeMultiplier(html, "2024-10-01"));
    }

    @Test
    void addsSeasonDateAndThemeBonusesWithoutPenalizingOtherYears() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String matchingSeason = """
                <html><head>
                  <meta name="date" content="2020-06-15">
                  <title>Gale guide</title>
                </head><body>Tara's Bazaar strategy</body></html>
                """;
        String outsideSeason = """
                <html><head>
                  <meta name="date" content="2020-08-15">
                  <title>Old Brawl Stars guide</title>
                </head><body>General strategy</body></html>
                """;

        HTMLHandler.PageScore matchingScore =
                handler.analyzePageScore(matchingSeason, "2020-05-01");
        HTMLHandler.PageScore outsideScore =
                handler.analyzePageScore(outsideSeason, "2020-05-01");

        assertEquals(1.0, matchingScore.timeMultiplier());
        assertEquals(40.0, matchingScore.seasonRelevanceBonus());
        assertEquals(0.55, outsideScore.timeMultiplier());
        assertEquals(0.0, outsideScore.seasonRelevanceBonus());
    }

    @Test
    void downranksAggregatorPagesWithoutBlockingThemAsFallbacks() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String html = "<html><head><title>Recent posts</title></head>"
                + "<body>Brawl Stars Bull guide</body></html>";

        HTMLHandler.PageScore score = handler.analyzePageScore(
                html,
                "2022-05-01",
                "https://brawlstars.fandom.com/wiki/Blog:Recent_posts?page=6");

        assertEquals(0.45, score.contentQualityMultiplier());
    }

    @Test
    void appliesYearBonusesForAllSeasonComparison() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String html2026 = "<html><head><meta name=\"date\" content=\"2026-02-10\"></head><body></body></html>";
        String html2025 = "<html><head><meta name=\"date\" content=\"2025-02-10\"></head><body></body></html>";
        String html2024 = "<html><head><meta name=\"date\" content=\"2024-02-10\"></head><body></body></html>";

        assertEquals(1.3, handler.calculateTimeMultiplier(html2026, ""));
        assertEquals(1.1, handler.calculateTimeMultiplier(html2025, ""));
        assertEquals(0.9, handler.calculateTimeMultiplier(html2024, ""));
    }

    @Test
    void appliesDateFilterAndPrioritizesRequestedSources() {
        TavilySearchService searchService = mock(TavilySearchService.class);
        HTMLHandler handler = new HTMLHandler(searchService);
        List<TavilySearchService.SearchResult> results = List.of(
                new TavilySearchService.SearchResult("Other", "https://example.com/guide", "Other"),
                new TavilySearchService.SearchResult(
                        "Brawlify", "https://brawlify.com/maps", "Maps"),
                new TavilySearchService.SearchResult(
                        "Reddit", "https://reddit.com/r/Brawlstars/comments/123", "Reddit"),
                new TavilySearchService.SearchResult(
                        "Forum", "https://forum.gamer.com.tw/guide", "Forum"));
        when(searchService.search(
                "寶石攻略 after:2025-12-02 before:2026-03-31"))
                .thenReturn(results);

        List<TavilySearchService.SearchResult> sorted =
                handler.search("寶石攻略", "2026-01-01");

        assertEquals("Forum", sorted.get(0).title());
        assertEquals("Reddit", sorted.get(1).title());
        assertEquals("Brawlify", sorted.get(2).title());
        assertEquals("Other", sorted.get(3).title());
        verify(searchService).search("寶石攻略 after:2025-12-02 before:2026-03-31");
        assertThrows(IllegalArgumentException.class,
                () -> handler.applyVersionFilter("guide", "not-a-date"));
    }

    @Test
    void fallsBackToYearAndSeasonThemeWhenStrictSeasonSearchIsSparse() {
        TavilySearchService searchService = mock(TavilySearchService.class);
        HTMLHandler handler = new HTMLHandler(searchService);
        List<TavilySearchService.SearchResult> strictResults = List.of(
                new TavilySearchService.SearchResult(
                        "Gale guide one", "https://example.com/strict-1", "Gale"),
                new TavilySearchService.SearchResult(
                        "Gale guide two", "https://example.com/strict-2", "Gale"));
        List<TavilySearchService.SearchResult> afterOnlyResults = List.of();
        List<TavilySearchService.SearchResult> yearResults = List.of(
                new TavilySearchService.SearchResult(
                        "Gale guide four", "https://example.com/year-1", "Gale 2020"),
                new TavilySearchService.SearchResult(
                        "Gale guide five", "https://example.com/year-2", "Gale 2020"));
        when(searchService.search(anyString())).thenAnswer(invocation -> {
            String query = invocation.getArgument(0);
            if (query.contains("before:2020-07-31")) {
                return strictResults;
            }
            if (query.contains("after:2020-04-01")) {
                return afterOnlyResults;
            }
            if (query.contains("\"2020\"")) {
                return yearResults;
            }
            return List.of();
        });
        when(searchService.searchSupplementary(anyString(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of());

        List<TavilySearchService.SearchResult> results =
                handler.search("Colt", "2020-05-01");

        assertEquals(4, results.size());
        ArgumentCaptor<String> queryCaptor = ArgumentCaptor.forClass(String.class);
        verify(searchService, times(3)).search(queryCaptor.capture());
        List<String> queries = queryCaptor.getAllValues();
        assertTrue(queries.get(0).contains("(\"Gale\" OR \"格爾\""));
        assertTrue(queries.get(0).contains("after:2020-04-01"));
        assertTrue(queries.get(0).contains("before:2020-07-31"));
        assertTrue(queries.get(1).contains("after:2020-04-01"));
        assertFalse(queries.get(1).contains("before:"));
        assertTrue(queries.get(2).contains("\"2020\""));
        assertFalse(queries.get(2).contains("after:"));
    }

    @Test
    void extractsOnlyRelatedUniqueLinksAndCountsTitleAndBodyMatches() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String html = """
                <html>
                  <head><title>Shelly Map</title></head>
                  <body>
                    <p>Shelly wins on this map. Shelly guide.</p>
                    <a href="/guide/one">One</a>
                    <a href="/guide/one">Duplicate</a>
                    <a href="https://reddit.com/r/Brawlstars/comments/123">Related</a>
                    <a href="https://unrelated.example/guide">Unrelated</a>
                    <a href="/guide/three">Three</a>
                    <a href="/guide/four">Four</a>
                  </body>
                </html>
                """;
        Keyword keyword = new Keyword("Shelly", 1.0, 0, 0);

        List<String> links = handler.getSubLinks(html, "https://brawlify.com/guides");
        handler.countKeywords(html, List.of(keyword));

        assertEquals(List.of(
                "https://brawlify.com/guide/one",
                "https://reddit.com/r/Brawlstars/comments/123",
                "https://brawlify.com/guide/three"), links);
        assertEquals(1, keyword.getTitleCount());
        assertEquals(2, keyword.getBodyCount());
    }

    @Test
    void rejectsNonHttpUrlsBeforeFetching() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> handler.getHTML("file:///etc/passwd"));

        assertTrue(error.getMessage().contains("HTTP"));
    }

    @Test
    void removesLayoutNoiseAndUsesWholeWordMatchingForShortEnglishNames() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String html = """
                <html>
                  <head><title>柯爾特連招教學</title></head>
                  <body>
                    <nav>代儲 賣帳號 禮包碼</nav>
                    <p>This guide is about both maximum range and Bo tips.</p>
                    <footer>極限威能 排位 代儲</footer>
                  </body>
                </html>
                """;
        Keyword bo = new Keyword("Bo", 1.0, 0, 0);
        Keyword max = new Keyword("Max", 1.0, 0, 0);

        handler.countKeywords(html, List.of(bo, max));
        HTMLHandler.PageScore score = handler.analyzePageScore(html);

        assertEquals(1, bo.getBodyCount());
        assertEquals(0, max.getBodyCount());
        assertEquals(0.0, score.commercialPenalty());
        assertEquals(1.15, score.languageAffinityMultiplier());
    }

    @Test
    void doesNotGiveTraditionalChineseBonusToSimplifiedTitles() {
        HTMLHandler handler = new HTMLHandler(mock(TavilySearchService.class));
        String html = "<html><head><title>荒野乱斗攻略</title></head><body>body</body></html>";

        assertEquals(1.0, handler.analyzePageScore(html).languageAffinityMultiplier());
    }
}
