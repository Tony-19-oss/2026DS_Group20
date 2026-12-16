package com.example.tavilysearch.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SearchResultQualityUtilTest {

    @Test
    void identifiesIndexAndArchivePagesAcrossDomains() {
        assertTrue(SearchResultQualityUtil.isAggregatePage(
                "Recent posts",
                "https://brawlstars.fandom.com/wiki/Blog:Recent_posts?page=6"));
        assertTrue(SearchResultQualityUtil.isAggregatePage(
                "Brawler category",
                "https://example.com/category/brawlers"));
        assertFalse(SearchResultQualityUtil.isAggregatePage(
                "Bull guide - Brawl Stars",
                "https://example.com/wiki/Bull"));
    }
}
