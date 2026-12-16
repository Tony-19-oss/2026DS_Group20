package com.example.tavilysearch.util;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class ExactSeasonFilterUtil {
    private static final int SEARCH_BUFFER_DAYS = 30;
    private static final NavigableSet<LocalDate> SEASON_START_DATES = new TreeSet<>();
    private static final Map<LocalDate, List<String>> SEASON_THEMES = Map.ofEntries(
            Map.entry(LocalDate.of(2020, 5, 1),
                    List.of("Gale", "格爾", "Tara's Bazaar", "塔拉的市集")),
            Map.entry(LocalDate.of(2020, 7, 1),
                    List.of("Summer of Monsters", "怪獸盛夏", "怪獸之夏")),
            Map.entry(LocalDate.of(2020, 9, 1),
                    List.of("Welcome to Starr Park", "Starr Park", "星妙樂園")),
            Map.entry(LocalDate.of(2020, 11, 1),
                    List.of("Holiday Getaway", "假日大作戰")),
            Map.entry(LocalDate.of(2021, 1, 1),
                    List.of("Starr Force", "星際艦隊", "星際部隊")),
            Map.entry(LocalDate.of(2021, 4, 1),
                    List.of("The Goldarm Gang", "Goldarm Gang", "淘金熱")),
            Map.entry(LocalDate.of(2021, 6, 1),
                    List.of("Jurassic Splash", "侏羅紀水花")),
            Map.entry(LocalDate.of(2021, 9, 1),
                    List.of("Once Upon a Brawl", "童話大亂鬥")),
            Map.entry(LocalDate.of(2021, 11, 1),
                    List.of("Brawlywood", "亂鬥好萊塢")),
            Map.entry(LocalDate.of(2022, 1, 1),
                    List.of("Year of the Tiger", "虎年大吉")),
            Map.entry(LocalDate.of(2022, 3, 1),
                    List.of("The Biodome", "Biodome", "生態穹頂")),
            Map.entry(LocalDate.of(2022, 5, 1),
                    List.of("The Stunt Show", "Stunt Show", "特技秀")),
            Map.entry(LocalDate.of(2022, 7, 1),
                    List.of("Deep Sea Brawl", "深海亂鬥")),
            Map.entry(LocalDate.of(2022, 9, 1),
                    List.of("Robot Factory", "機器人工廠")),
            Map.entry(LocalDate.of(2022, 11, 1),
                    List.of("Ghost Station", "車站驚魂")),
            Map.entry(LocalDate.of(2023, 1, 1),
                    List.of("Candyland", "糖果天地")),
            Map.entry(LocalDate.of(2023, 3, 1),
                    List.of("Mystery at the Hub", "謎團重重")),
            Map.entry(LocalDate.of(2023, 5, 1),
                    List.of("Rescue Rangers", "救援行動")),
            Map.entry(LocalDate.of(2023, 7, 1),
                    List.of("Enchanted Woods", "魔法森林")),
            Map.entry(LocalDate.of(2023, 9, 1),
                    List.of("Back to Ranger Ranch", "重返荒野")),
            Map.entry(LocalDate.of(2023, 11, 1),
                    List.of("Bizarre Circus", "怪誕馬戲團")));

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

    public static LocalDate getSeasonSearchStartDate(LocalDate startDate) {
        requireSeasonStart(startDate);
        return startDate.minusDays(SEARCH_BUFFER_DAYS);
    }

    public static LocalDate getSeasonSearchEndDate(LocalDate startDate) {
        requireSeasonStart(startDate);
        LocalDate seasonEnd = getNextSeasonDate(startDate);
        if (seasonEnd == null) {
            seasonEnd = startDate.plusMonths(2);
        }
        return seasonEnd.plusDays(SEARCH_BUFFER_DAYS);
    }

    public static boolean isWithinSeasonSearchWindow(LocalDate pageDate, LocalDate startDate) {
        if (pageDate == null || !isSeasonStart(startDate)) {
            return false;
        }
        return !pageDate.isBefore(getSeasonSearchStartDate(startDate))
                && pageDate.isBefore(getSeasonSearchEndDate(startDate));
    }

    public static List<String> getSeasonThemes(LocalDate startDate) {
        if (startDate == null) {
            return List.of();
        }
        return SEASON_THEMES.getOrDefault(startDate, List.of());
    }

    public static List<String> getSeasonThemes(String startDate) {
        if (startDate == null || startDate.isBlank()) {
            return List.of();
        }
        return getSeasonThemes(LocalDate.parse(startDate.trim()));
    }

    public static boolean containsSeasonTheme(String text, String startDate) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalizedText = text.toLowerCase(java.util.Locale.ROOT);
        return getSeasonThemes(startDate).stream().anyMatch(theme -> {
            String normalizedTheme = theme.toLowerCase(java.util.Locale.ROOT);
            if (theme.codePoints().anyMatch(codePoint ->
                    Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN)) {
                return normalizedText.contains(normalizedTheme);
            }
            Pattern pattern = Pattern.compile(
                    "(?<![A-Za-z0-9])" + Pattern.quote(normalizedTheme) + "(?![A-Za-z0-9])");
            return pattern.matcher(normalizedText).find();
        });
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
        if (nextSeasonDate == null && isSeasonStart(startDate)) {
            nextSeasonDate = startDate.plusMonths(2);
        }
        return !pageDate.isBefore(startDate)
                && (nextSeasonDate == null || pageDate.isBefore(nextSeasonDate));
    }

    public static boolean isInSeason(LocalDate pageDate, String startDate) {
        if (pageDate == null || startDate == null || startDate.isBlank()) {
            return false;
        }
        return isInSeason(pageDate, LocalDate.parse(startDate.trim()));
    }

    private static void requireSeasonStart(LocalDate startDate) {
        if (!isSeasonStart(startDate)) {
            throw new IllegalArgumentException("startDate must be a valid season start date");
        }
    }
}
