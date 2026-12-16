package com.example.tavilysearch.util;

import java.time.LocalDate;
import java.util.Collections;
import java.util.NavigableSet;
import java.util.TreeSet;

public final class ExactSeasonFilterUtil {
    private static final NavigableSet<LocalDate> SEASON_START_DATES = new TreeSet<>();

    static {
        addSeasonStarts(2020, 5, 7, 9, 11);
        addSeasonStarts(2021, 1, 4, 6, 9, 11);
        addSeasonStarts(2022, 1, 3, 5, 7, 9, 11);
        addSeasonStarts(2023, 1, 3, 5, 7, 9, 11);
        addSeasonStarts(2024, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        addSeasonStarts(2025, 1, 3, 5, 7, 9, 11);
        addSeasonStarts(2026, 1, 3, 4, 7, 9, 11);
    }

    private ExactSeasonFilterUtil() {
    }

    private static void addSeasonStarts(int year, int... months) {
        for (int month : months) {
            SEASON_START_DATES.add(LocalDate.of(year, month, 1));
        }
    }

    public static NavigableSet<LocalDate> getSeasonStartDates() {
        return Collections.unmodifiableNavigableSet(SEASON_START_DATES);
    }

    public static boolean isSeasonStart(LocalDate startDate) {
        return startDate != null && SEASON_START_DATES.contains(startDate);
    }

    public static LocalDate getNextSeasonDate(LocalDate startDate) {
        if (startDate == null || !SEASON_START_DATES.contains(startDate)) {
            throw new IllegalArgumentException("startDate must be a valid season start date");
        }
        return SEASON_START_DATES.higher(startDate);
    }

    public static LocalDate getNextSeasonDate(String startDate) {
        if (startDate == null || startDate.isBlank()) {
            return null;
        }
        return getNextSeasonDate(LocalDate.parse(startDate.trim()));
    }

    public static boolean isInSeason(LocalDate pageDate, LocalDate startDate) {
        if (pageDate == null || startDate == null) {
            return false;
        }
        LocalDate nextSeasonDate = getNextSeasonDate(startDate);
        return !pageDate.isBefore(startDate)
                && (nextSeasonDate == null || pageDate.isBefore(nextSeasonDate));
    }

    public static boolean isInSeason(LocalDate pageDate, String startDate) {
        if (pageDate == null || startDate == null || startDate.isBlank()) {
            return false;
        }
        return isInSeason(pageDate, LocalDate.parse(startDate.trim()));
    }
}
