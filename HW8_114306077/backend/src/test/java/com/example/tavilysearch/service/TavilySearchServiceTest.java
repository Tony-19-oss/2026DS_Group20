package com.example.tavilysearch.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TavilySearchServiceTest {

    @Test
    void expandsChineseBrawlerNameWithEnglishAliasAndGameContext() {
        String searchQuery = TavilySearchService.buildSearchQuery("雪莉");

        assertTrue(searchQuery.contains("雪莉"));
        assertTrue(searchQuery.contains("Shelly"));
        assertTrue(searchQuery.contains("荒野亂鬥"));
        assertTrue(searchQuery.contains("Brawl Stars"));
    }

    @Test
    void quotesKnownBrawlerAliasesInSearchQuery() {
        String searchQuery = TavilySearchService.buildSearchQuery("沙迪");

        assertTrue(searchQuery.contains("\"沙迪\""));
        assertTrue(searchQuery.contains("\"Sandy\""));
        assertTrue(searchQuery.contains("\"莎迪\""));
    }

    @Test
    void keepsSearchTargetSeparateFromSeasonThemeAlternatives() {
        String searchQuery = TavilySearchService.buildSearchQuery(
                "Colt (\"Gale\" OR \"格爾\") after:2020-04-01 before:2020-07-31");

        assertTrue(searchQuery.contains("(\"Colt\" OR \"柯爾特\")"));
        assertTrue(searchQuery.contains("\"Gale\""));
        assertTrue(searchQuery.contains("\"格爾\""));
        assertTrue(searchQuery.contains("after:2020-04-01"));
        assertTrue(searchQuery.contains("before:2020-07-31"));
    }

    @Test
    void quotesAnyUnmappedBrawlerQueryToo() {
        String searchQuery = TavilySearchService.buildSearchQuery("Colt");

        assertTrue(searchQuery.contains("\"Colt\""));
    }

    @Test
    void ranksBrawlStarsShellyResultsAboveUnrelatedShellyResults() {
        TavilySearchService.SearchResult unrelated = new TavilySearchService.SearchResult(
                "Shelly's fashion blog",
                "https://example.com/shelly",
                "Personal lifestyle stories.");
        TavilySearchService.SearchResult brawlStars = new TavilySearchService.SearchResult(
                "Shelly guide - Brawl Stars",
                "https://reddit.com/r/Brawlstars/comments/example",
                "雪莉 is a Brawl Stars brawler.");

        List<TavilySearchService.SearchResult> ranked =
                TavilySearchService.rankResults("雪莉", List.of(unrelated, brawlStars));

        assertEquals(brawlStars, ranked.get(0));
    }

    @Test
    void demotesPagesWithoutTargetAndBoostsTargetInTitle() {
        TavilySearchService.SearchResult irrelevant = new TavilySearchService.SearchResult(
                "Brawl Stars strategy guide",
                "https://brawlify.com/",
                "荒野亂鬥攻略造型改版極限威能星徽。");
        TavilySearchService.SearchResult targetOnlyInContent = new TavilySearchService.SearchResult(
                "Brawl Stars strategy",
                "https://example.com/sandy",
                "Sandy guide and build");
        TavilySearchService.SearchResult targetInTitle = new TavilySearchService.SearchResult(
                "Sandy guide - Brawl Stars",
                "https://example.com/sandy-guide",
                "Brawl Stars strategy guide");

        List<TavilySearchService.SearchResult> ranked = TavilySearchService.rankResults(
                "沙迪", List.of(irrelevant, targetOnlyInContent, targetInTitle));

        assertEquals(targetInTitle, ranked.get(0));
        assertEquals(targetOnlyInContent, ranked.get(1));
        assertEquals(irrelevant, ranked.get(2));
    }

    @Test
    void ranksBrawlerArticlesAboveMatchingAggregatorPages() {
        TavilySearchService.SearchResult aggregator = new TavilySearchService.SearchResult(
                "Recent posts",
                "https://brawlstars.fandom.com/wiki/Blog:Recent_posts?page=6",
                "Brawl Stars Bull guide and other recent community posts.");
        TavilySearchService.SearchResult article = new TavilySearchService.SearchResult(
                "Bull guide - Brawl Stars",
                "https://example.com/bull-guide",
                "Bull is a Brawl Stars brawler with strong gadgets.");

        List<TavilySearchService.SearchResult> ranked =
                TavilySearchService.rankResults("狂牛", List.of(aggregator, article));

        assertEquals(article, ranked.get(0));
        assertEquals(aggregator, ranked.get(1));
    }
}
