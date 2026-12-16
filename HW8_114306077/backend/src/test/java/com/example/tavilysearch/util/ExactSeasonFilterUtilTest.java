package com.example.tavilysearch.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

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
}
