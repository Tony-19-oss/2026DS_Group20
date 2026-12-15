package com.example.tavilysearch.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class KeywordMapperTest {

    private final KeywordMapper keywordMapper = new KeywordMapper();

    @Test
    void mapsChineseAndEnglishTermsInBothDirections() {
        List<String> chineseSearch = keywordMapper.getMappedKeywords("寶石");
        assertTrue(chineseSearch.contains("Gem Grab"));
        assertTrue(chineseSearch.contains("Gems"));
        assertTrue(keywordMapper.getMappedKeywords("Shelly").contains("雪莉"));
    }

    @Test
    void mapsPartialEnglishPhrasesAndRelatedStrategyTerms() {
        assertTrue(keywordMapper.getMappedKeywords("Solo").contains("荒野決鬥"));
        assertTrue(keywordMapper.getMappedKeywords("陣容").contains("Win Rate"));
        assertTrue(keywordMapper.getMappedKeywords("Maps").contains("地圖"));
    }
}
