package com.example.tavilysearch.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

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

    @Test
    void leavesUnrecognizedQueriesSearchableWithoutTreatingThemAsKnownNames() {
        assertTrue(keywordMapper.getMappedKeywords("牛肉麵").contains("牛肉麵"));
        org.junit.jupiter.api.Assertions.assertFalse(keywordMapper.hasKnownKeyword("牛肉麵"));
        org.junit.jupiter.api.Assertions.assertFalse(keywordMapper.hasKnownKeyword("台積電"));
    }

    @Test
    void resolvesAndQuotesBrawlerAliases() {
        assertTrue(keywordMapper.getMappedKeywords("沙迪").contains("Sandy"));
        assertTrue(KeywordMapper.getEntityAliases("Sandy").containsAll(
                List.of("沙迪", "Sandy")));
        assertEquals("(\"沙迪\" OR \"Sandy\" OR \"莎迪\") 攻略",
                KeywordMapper.quoteTargetQuery("沙迪 Sandy 攻略"));
        assertEquals("(\"Colt\" OR \"柯爾特\")",
                KeywordMapper.quoteTargetQuery("Colt"));
    }

    @Test
    void mapsTheFullCurrentBrawlerRosterAndTraditionalChineseNames() {
        assertTrue(keywordMapper.getKnownTerms().containsAll(
                List.of("Colt", "柯爾特", "Vince", "文斯", "Glowy", "格魯伊")));
        assertEquals(keywordMapper.getKnownTerms(), keywordMapper.getAllKeywords());
        assertTrue(keywordMapper.hasKnownKeyword("柯爾特"));
        assertTrue(keywordMapper.getMappedKeywords("賴瑞和羅瑞").contains("Larry & Lawrie"));
        assertTrue(keywordMapper.getMappedKeywords("排位").contains("Ranked"));
    }

    @Test
    void mapsExpandedModesCombatRolesAndProgressionTerms() {
        assertTrue(keywordMapper.getMappedKeywords("Wipeout").contains("終極淘汰賽"));
        assertTrue(keywordMapper.getMappedKeywords("DPS").contains("傷害"));
        assertTrue(keywordMapper.getMappedKeywords("Sniper").contains("射手"));
        assertTrue(keywordMapper.getMappedKeywords("Starr Drops").contains("星妙驚喜"));
        assertTrue(keywordMapper.getMappedKeywords("Bling").contains("星妙幣"));
    }

    @Test
    void doesNotMatchShortBrawlerNamesInsideOtherNames() {
        assertEquals(List.of("Bo", "鷹獵人 爆"), KeywordMapper.getEntityAliases("Bo"));
        assertFalse(keywordMapper.getMappedKeywords("Bo").contains("Bonnie"));
        assertFalse(keywordMapper.getMappedKeywords("Bo").contains("Bolt"));
        assertFalse(keywordMapper.hasKnownKeyword("Bob"));
    }
}
