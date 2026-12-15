package com.example.tavilysearch.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tavilysearch.model.Keyword;

class HTMLHandlerTest {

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
        when(searchService.search("寶石攻略 after:2026-01-01")).thenReturn(results);

        List<TavilySearchService.SearchResult> sorted =
                handler.search("寶石攻略", "2026-01-01");

        assertEquals("Forum", sorted.get(0).title());
        assertEquals("Reddit", sorted.get(1).title());
        assertEquals("Brawlify", sorted.get(2).title());
        assertEquals("Other", sorted.get(3).title());
        verify(searchService).search("寶石攻略 after:2026-01-01");
        assertThrows(IllegalArgumentException.class,
                () -> handler.applyVersionFilter("guide", "not-a-date"));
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
}
