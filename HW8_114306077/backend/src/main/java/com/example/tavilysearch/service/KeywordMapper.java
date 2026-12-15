package com.example.tavilysearch.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

@Component
public class KeywordMapper {

    private Map<String, List<String>> dict = new HashMap<>();

    public KeywordMapper() {
        addGroup("寶石", "寶石爭霸戰", "寶石爭霸", "Gem Grab", "Gems");
        addGroup("雪莉", "Shelly");
        addGroup("荒野決鬥", "吃雞", "Showdown", "Solo Showdown", "Duo Showdown");
        addGroup("亂鬥足球", "Brawl Ball");
        addGroup("陣容", "攻略", "強度", "Meta", "Tier List", "Win Rate", "Comp", "Build");
        addGroup("地圖", "Map", "Maps");
    }

    public List<String> getMappedKeywords(String input) {
        if (input == null || input.isBlank()) {
            return List.of();
        }

        Set<String> mapped = new LinkedHashSet<>();
        mapped.add(input);
        String normalizedInput = normalize(input);
        for (Map.Entry<String, List<String>> entry : dict.entrySet()) {
            String normalizedKey = normalize(entry.getKey());
            if (normalizedInput.equals(normalizedKey)
                    || normalizedInput.length() >= 2
                            && (normalizedInput.contains(normalizedKey)
                                    || normalizedKey.contains(normalizedInput))) {
                mapped.add(entry.getKey());
                mapped.addAll(entry.getValue());
            }
        }
        return new ArrayList<>(mapped);
    }

    private void addGroup(String... keywords) {
        List<String> group = List.of(keywords);
        for (String keyword : group) {
            List<String> relatedKeywords = new ArrayList<>(group);
            relatedKeywords.remove(keyword);
            dict.put(keyword, relatedKeywords);
        }
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
