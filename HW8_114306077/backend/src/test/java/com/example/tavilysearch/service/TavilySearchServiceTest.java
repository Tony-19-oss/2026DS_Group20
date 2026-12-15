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
}
