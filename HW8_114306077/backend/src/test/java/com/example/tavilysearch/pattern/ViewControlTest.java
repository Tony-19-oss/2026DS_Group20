package com.example.tavilysearch.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tavilysearch.datastructure.Node;

class ViewControlTest {

    @Test
    void validatesAndDispatchesNormalizedSearchRequest() {
        Facade facade = mock(Facade.class);
        List<Node> expected = List.of(new Node("Shelly build", "https://example.com/guide"));
        when(facade.executeStrategySearch("Shelly", "2026-01-01")).thenReturn(expected);
        ViewControl viewControl = new ViewControl(facade);

        assertEquals(expected, viewControl.handleSearchRequest("  Shelly  ", "2026-01-01"));
        verify(facade).executeStrategySearch("Shelly", "2026-01-01");
    }

    @Test
    void rejectsBlankQueriesAndInvalidDates() {
        ViewControl viewControl = new ViewControl(mock(Facade.class));

        assertThrows(InvalidSearchRequestException.class,
                () -> viewControl.handleSearchRequest("   ", null));
        assertThrows(InvalidSearchRequestException.class,
                () -> viewControl.handleSearchRequest("Shelly", "not-a-date"));
    }
}
