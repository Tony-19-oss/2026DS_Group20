package com.example.tavilysearch.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class TargetEntityMatcherTest {

    @Test
    void countsTitleBodyAndSearchSummaryOccurrences() {
        String html = """
                <html><head><title>Sandy</title></head>
                <body>Brawl Stars 沙迪 strategy</body></html>
                """;

        assertEquals(3, TargetEntityMatcher.countPageOccurrences(
                html, "Sandy guide", List.of("沙迪", "Sandy")));
    }

    @Test
    void avoidsCountingSyntheticSnippetFallbackAsPageBody() {
        String html = """
                <html>
                  <head>
                    <title>Sandy</title>
                    <meta name="brawl-snippet-fallback" content="true">
                  </head>
                  <body>Sandy guide summary for a Brawl Stars brawler</body>
                </html>
                """;

        assertEquals(2, TargetEntityMatcher.countPageOccurrences(
                html, "Sandy guide summary for a Brawl Stars brawler", List.of("Sandy")));
    }

    @Test
    void matchesEnglishBrawlerNamesAsWholeWords() {
        assertEquals(0, TargetEntityMatcher.countOccurrences(
                "about a flash kitchen", List.of("Bo", "Ash", "Kit")));
        assertEquals(3, TargetEntityMatcher.countOccurrences(
                "Bo and Ash equip a Kit", List.of("Bo", "Ash", "Kit")));
    }

    @Test
    void requiresGameContextForEntityMatches() {
        assertFalse(TargetEntityMatcher.containsRelevantTarget(
                "Bull guide", "A bull market overview", List.of("Bull", "狂牛")));
        assertTrue(TargetEntityMatcher.containsRelevantTarget(
                "Bull guide - Brawl Stars",
                "Bull is a brawler with strong gadgets",
                List.of("Bull", "狂牛")));
    }
}
