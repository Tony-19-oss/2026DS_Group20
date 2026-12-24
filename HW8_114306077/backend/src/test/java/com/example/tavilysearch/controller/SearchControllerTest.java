package com.example.tavilysearch.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.tavilysearch.datastructure.Node;
import com.example.tavilysearch.pattern.InvalidSearchRequestException;
import com.example.tavilysearch.pattern.ViewControl;
import com.example.tavilysearch.service.KeywordMapper;
import com.example.tavilysearch.service.SearchException;

@WebMvcTest(SearchController.class)
class SearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ViewControl viewControl;

    @MockitoBean
    private KeywordMapper keywordMapper;

    @Test
    void rendersStrategyResultsAndPassesDateToMediator() throws Exception {
        when(keywordMapper.getKnownTerms()).thenReturn(Set.of("雪莉", "Shelly"));
        when(viewControl.handleSearchRequest("Shelly", "2026-01-01"))
                .thenReturn(List.of(new Node("Shelly guide", "https://example.com/guide")));

        String html = mockMvc.perform(
                        get("/").param("query", "Shelly").param("afterDate", "2026-01-01"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Shelly guide")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SCORE")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("0.00")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("READY!")))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("brawl-loading-star.apng")))
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(html.contains("challenge-celebration"));

        verify(viewControl).handleSearchRequest("Shelly", "2026-01-01");
    }

    @Test
    void showsGameModalForInvalidInputAndUsesDefaultDate() throws Exception {
        when(viewControl.handleSearchRequest("", ""))
                .thenThrow(new InvalidSearchRequestException("請輸入搜尋關鍵字。"));

        mockMvc.perform(get("/").param("query", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("searchFeedback")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("請輸入搜尋關鍵字。")));

        verify(viewControl).handleSearchRequest("", "");
    }

    @Test
    void showsGameModalForEmptyResultsAndSearchFailures() throws Exception {
        when(viewControl.handleSearchRequest("Shelly", ""))
                .thenReturn(List.of());
        mockMvc.perform(get("/").param("query", "Shelly"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("目前沒有找到戰術資料")));

        when(viewControl.handleSearchRequest("Meta", ""))
                .thenThrow(new SearchException("搜尋服務尚未設定。"));
        mockMvc.perform(get("/").param("query", "Meta"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("搜尋服務尚未設定。")));
    }

    @Test
    void showsNonBlockingExpansionNoticeForUnknownLowScoringQuery() throws Exception {
        when(keywordMapper.getKnownTerms()).thenReturn(Set.of("雪莉", "Shelly"));
        when(viewControl.handleSearchRequest("牛肉麵", ""))
                .thenReturn(List.of(new Node(
                        "荒野亂鬥攻略延伸資料",
                        "https://example.com/guide")));
        when(viewControl.isKnownKeyword("牛肉麵")).thenReturn(false);

        mockMvc.perform(get("/").param("query", "牛肉麵"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "並非標準英雄或模式名稱")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "荒野亂鬥攻略延伸資料")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "brawl-stars-clown.gif")));

        verify(viewControl).handleSearchRequest("牛肉麵", "");
    }

    @Test
    void treatsCloseBrawlerMisspellingsAsInDomain() throws Exception {
        when(keywordMapper.getKnownTerms()).thenReturn(Set.of("雪莉", "Shelly"));
        when(keywordMapper.getAllKeywords()).thenReturn(Set.of("雪莉", "Shelly", "Sandy", "Colt"));
        when(viewControl.isKnownKeyword("Shellyy")).thenReturn(false);
        when(viewControl.handleSearchRequest("Shellyy", ""))
                .thenReturn(List.of(new Node("Shelly guide", "https://example.com")));

        String html = mockMvc.perform(get("/").param("query", "Shellyy"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "你是不是想找（荒野亂鬥相關）：")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "/?query=Shelly")))
                .andReturn().getResponse().getContentAsString();

        org.junit.jupiter.api.Assertions.assertTrue(html.contains("Shelly guide"));
        org.junit.jupiter.api.Assertions.assertFalse(html.contains("challenge-celebration"));
    }

    @Test
    void recommendsBrawlKeywordsForOutOfDomainQueries() throws Exception {
        when(keywordMapper.getKnownTerms()).thenReturn(Set.of("沙迪", "雪莉", "Sandy"));
        when(keywordMapper.getAllKeywords()).thenReturn(Set.of("沙迪", "雪莉", "Sandy", "Colt"));
        when(viewControl.isKnownKeyword("沙發")).thenReturn(false);
        when(viewControl.handleSearchRequest("沙發", ""))
                .thenReturn(List.of(new Node("荒野亂鬥攻略", "https://example.com/guide")));

        mockMvc.perform(get("/").param("query", "沙發"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "你是不是想找（荒野亂鬥相關）：")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "/?query=%E6%B2%99%E8%BF%AA")));
    }

    @Test
    void doesNotShowRecommendationsWhenQueryIsKnownAndHasResults() throws Exception {
        when(keywordMapper.getKnownTerms()).thenReturn(Set.of("雪莉", "Shelly"));
        when(keywordMapper.getAllKeywords()).thenReturn(Set.of("雪莉", "Shelly", "Sandy"));
        when(viewControl.isKnownKeyword("Shelly")).thenReturn(true);
        when(viewControl.handleSearchRequest("Shelly", ""))
                .thenReturn(List.of(new Node("Shelly guide", "https://example.com/guide")));

        String html = mockMvc.perform(get("/").param("query", "Shelly"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        org.junit.jupiter.api.Assertions.assertFalse(html.contains("你是不是想找（荒野亂鬥相關）："));
    }
}
