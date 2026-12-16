package com.example.tavilysearch.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class ExactSeasonFilterUtilTest {

    @Test
    void containsFortyFiveSeasonStartsAndFindsNextBoundary() {
        assertEquals(45, ExactSeasonFilterUtil.getSeasonStartDates().size());
        assertEquals(LocalDate.of(2024, 10, 1),
                ExactSeasonFilterUtil.getNextSeasonDate(LocalDate.of(2024, 9, 1)));
        assertNull(ExactSeasonFilterUtil.getNextSeasonDate(LocalDate.of(2026, 11, 1)));
    }

    @Test
    void checksExactHalfOpenSeasonRange() {
        assertTrue(ExactSeasonFilterUtil.isInSeason(
                LocalDate.of(2024, 9, 30),
                LocalDate.of(2024, 9, 1)));
        assertFalse(ExactSeasonFilterUtil.isInSeason(
                LocalDate.of(2024, 10, 1),
                LocalDate.of(2024, 9, 1)));
    }

    @Test
    void buildsBufferedSearchRangeFromSeasonBoundaries() {
        assertEquals(LocalDate.of(2020, 4, 1),
                ExactSeasonFilterUtil.getSeasonSearchStartDate(LocalDate.of(2020, 5, 1)));
        assertEquals(LocalDate.of(2020, 7, 31),
                ExactSeasonFilterUtil.getSeasonSearchEndDate(LocalDate.of(2020, 5, 1)));
        assertEquals(LocalDate.of(2027, 1, 31),
                ExactSeasonFilterUtil.getSeasonSearchEndDate(LocalDate.of(2026, 11, 1)));
        assertTrue(ExactSeasonFilterUtil.isWithinSeasonSearchWindow(
                LocalDate.of(2020, 4, 15), LocalDate.of(2020, 5, 1)));
        assertFalse(ExactSeasonFilterUtil.isWithinSeasonSearchWindow(
                LocalDate.of(2020, 8, 1), LocalDate.of(2020, 5, 1)));
    }

    @Test
    void resolvesEarlySeasonThemesAndMatchesThemWithoutEnglishSubstrings() {
        assertTrue(ExactSeasonFilterUtil.getSeasonThemes("2020-05-01")
                .containsAll(List.of("Gale", "格爾")));
        assertTrue(ExactSeasonFilterUtil.getSeasonThemes("2020-07-01")
                .contains("怪獸盛夏"));
        assertTrue(ExactSeasonFilterUtil.getSeasonThemes("2020-09-01")
                .contains("星妙樂園"));
        assertTrue(ExactSeasonFilterUtil.getSeasonThemes("2021-01-01")
                .contains("星際艦隊"));
        assertTrue(ExactSeasonFilterUtil.containsSeasonTheme(
                "The Gale guide", "2020-05-01"));
        assertFalse(ExactSeasonFilterUtil.containsSeasonTheme(
                "Art galleries guide", "2020-05-01"));
    }
}
