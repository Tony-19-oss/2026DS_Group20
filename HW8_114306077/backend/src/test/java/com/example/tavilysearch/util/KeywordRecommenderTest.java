package com.example.tavilysearch.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class KeywordRecommenderTest {

    @Test
    void computesLevenshteinDistanceForEnglishAndChinese() {
        assertEquals(0, KeywordRecommender.levenshteinDistance("sandy", "sandy"));
        assertEquals(1, KeywordRecommender.levenshteinDistance("sandi", "sandy"));
        assertEquals(1, KeywordRecommender.levenshteinDistance("沙發", "沙迪"));
        assertEquals(3, KeywordRecommender.levenshteinDistance("", "鴉里昂"));
    }

    @Test
    void recommendsClosestKeywordsForTyposAndSkipsExactMatchesCaseInsensitively() {
        List<String> keywords = List.of("Sandy", "Sandi", "sandi", "Mandy", "Colt", "Shelly");

        List<String> recommendations = KeywordRecommender.recommend("Sandi", keywords, 3);

        assertEquals(3, recommendations.size());
        assertFalse(recommendations.contains("Sandi"));
        assertFalse(recommendations.contains("sandi"));
        assertEquals("Sandy", recommendations.get(0));
        assertEquals("Mandy", recommendations.get(1));
    }

    @Test
    void boostsKeywordsWithSubstringContainment() {
        List<String> keywords = List.of("狂牛", "寶石", "亂鬥足球", "足球模式");

        List<String> recommendations = KeywordRecommender.recommend("足球", keywords, 2);

        assertEquals(List.of("亂鬥足球", "足球模式"), recommendations);
    }

    @Test
    void stillReturnsTopKKeywordsForOutOfDomainQueries() {
        List<String> keywords = List.of("沙迪", "莎迪", "雪莉", "柯爾特", "Sandy");

        List<String> recommendations = KeywordRecommender.recommend("沙發", keywords, 3);

        assertEquals(3, recommendations.size());
        assertEquals("沙迪", recommendations.get(0));

        List<String> unrelated = KeywordRecommender.recommend("牛肉麵", keywords, 3);
        assertEquals(3, unrelated.size());
    }

    @Test
    void prefersCoreGameTermsWhenEditDistanceAndLengthAreTied() {
        List<String> keywords = List.of("阿信", "梅格", "排位", "艾謎");

        List<String> recommendations = KeywordRecommender.recommend("沙發", keywords, 2);

        assertEquals("排位", recommendations.get(0));
    }

    @Test
    void returnsEmptyListForBlankOrInvalidInputs() {
        List<String> keywords = List.of("Sandy", "Shelly");

        assertTrue(KeywordRecommender.recommend("", keywords, 3).isEmpty());
        assertTrue(KeywordRecommender.recommend("Sandy", List.of(), 3).isEmpty());
        assertTrue(KeywordRecommender.recommend("Sandy", keywords, 0).isEmpty());
    }
}
