package com.example.tavilysearch.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.example.tavilysearch.datastructure.Node;
import com.example.tavilysearch.service.HTMLHandler;
import com.example.tavilysearch.service.KeywordMapper;
import com.example.tavilysearch.service.TavilySearchService;

class FacadeTest {

    @Test
    void buildsAndRanksWeightedSearchTreeAndRegistersSingleton() {
        String parentUrl = "https://brawlify.com/guide/gem-grab";
        String childUrl = "https://brawlify.com/guide/gem-grab-map";
        String parentHtml = """
                <html><head><title>寶石</title></head>
                <body>Gem Grab Gems <a href="/guide/gem-grab-map">Map guide</a></body></html>
                """;
        String childHtml = """
                <html><head><title>Gem Grab</title></head><body>Gems</body></html>
                """;
        HTMLHandler htmlHandler = spy(new HTMLHandler(mock(TavilySearchService.class)));
        doReturn(List.of(new TavilySearchService.SearchResult(
                "Gem Grab strategy", parentUrl, "Gem Grab Gems")))
                .when(htmlHandler).search(anyString(), eq("2026-01-01"));
        doReturn(parentHtml).when(htmlHandler).getHTML(parentUrl);
        doReturn(childHtml).when(htmlHandler).getHTML(childUrl);

        Facade facade = new Facade(htmlHandler, new KeywordMapper());
        List<Node> ranked = facade.executeStrategySearch("寶石", "2026-01-01");

        assertSame(facade, Facade.getInstance());
        assertEquals(2, ranked.size());
        assertEquals(parentUrl, ranked.get(0).getUrl());
        assertEquals(childUrl, ranked.get(0).getChildren().get(0).getUrl());
        assertTrue(ranked.get(0).getSum() > ranked.get(1).getSum());
        assertEquals(2.0, ranked.get(0).getKeywords().stream()
                .filter(keyword -> keyword.getName().equals("寶石"))
                .findFirst().orElseThrow().getWeight());
        assertEquals(1.0, ranked.get(0).getKeywords().stream()
                .filter(keyword -> keyword.getName().equals("Gem Grab"))
                .findFirst().orElseThrow().getWeight());

        ArgumentCaptor<String> expandedQuery = ArgumentCaptor.forClass(String.class);
        verify(htmlHandler).search(expandedQuery.capture(), eq("2026-01-01"));
        assertTrue(expandedQuery.getValue().contains("寶石"));
        assertTrue(expandedQuery.getValue().contains("Gem Grab"));
    }

    @Test
    void searchKeywordCommandUsesRegisteredFacadeSingleton() {
        HTMLHandler htmlHandler = mock(HTMLHandler.class);
        doReturn(List.of()).when(htmlHandler).search(anyString(), isNull());
        new Facade(htmlHandler, new KeywordMapper());

        List<Node> result = new SearchKeywordCommand("Shelly", null).execute();

        assertTrue(result.isEmpty());
    }
}
