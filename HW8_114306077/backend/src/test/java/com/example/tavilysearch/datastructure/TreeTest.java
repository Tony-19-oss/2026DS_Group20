package com.example.tavilysearch.datastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tavilysearch.model.Keyword;

class TreeTest {

    @Test
    void calculateSumUsesTitleBodyAndChildWeightsAndRankSortsDescending() {
        Node virtualRoot = new Node("virtual root", "");
        Node parent = new Node("parent", "https://example.com/parent");
        Node child = new Node("child", "https://example.com/child");
        Node other = new Node("other", "https://example.com/other");

        parent.getKeywords().add(new Keyword("parent keyword", 2.0, 2, 1));
        child.getKeywords().add(new Keyword("child keyword", 1.0, 1, 2));
        other.getKeywords().add(new Keyword("other keyword", 1.0, 2, 2));
        parent.getChildren().add(child);
        virtualRoot.getChildren().add(parent);
        virtualRoot.getChildren().add(other);

        assertEquals(7.0, new Keyword("weighted", 1.0, 2, 1).getScore());
        assertEquals(16.5, parent.calculateSum(), 0.0001);
        virtualRoot.calculateSum();

        Tree tree = new Tree(virtualRoot);
        assertIterableEquals(List.of(parent, other, child), tree.rank());
    }

    @Test
    void givesUnmatchedPagesANonZeroBaselineScore() {
        Node page = new Node("Unmatched result", "https://example.com");

        assertEquals(0.25, page.calculateSum());
    }

    @Test
    void addsSeasonRelevanceBonusWithoutApplyingHistoricalDecay() {
        Node page = new Node("Season result", "https://example.com");
        page.setSeasonRelevanceBonus(25.0);
        page.setTimeMultiplier(1.0);

        assertEquals(25.0, page.calculateSum());
    }

    @Test
    void dampensExcessiveBodyKeywordRepetitionAndClampsPenalizedScoreToZero() {
        Keyword normal = new Keyword("Shelly", 1.0, 0, 5);
        Keyword stuffed = new Keyword("Shelly", 1.0, 0, 100);
        assertEquals(5.0, normal.getScore());
        org.junit.jupiter.api.Assertions.assertTrue(stuffed.getScore() > normal.getScore());
        org.junit.jupiter.api.Assertions.assertTrue(stuffed.getScore() < 12.0);

        Node adPage = new Node("Ad page", "https://forum.gamer.com.tw/ad");
        adPage.setCommercialPenalty(-50.0);
        adPage.setDomainAuthorityMultiplier(1.25);
        assertEquals(0.0, adPage.calculateSum());
    }

    @Test
    void rankTopKDeduplicatesUrlsAndReturnsHighestScoringNodes() {
        Node root = new Node("root", "");
        Node a = new Node("A", "https://example.com/a");
        Node dupLower = new Node("Shared low", "https://example.com/shared");
        Node dupHigher = new Node("Shared high", "https://example.com/shared");
        Node b = new Node("B", "https://example.com/b");
        Node c = new Node("C", "https://example.com/c");

        a.setSum(10.0);
        dupLower.setSum(2.0);
        dupHigher.setSum(8.0);
        b.setSum(6.0);
        c.setSum(4.0);
        root.getChildren().addAll(List.of(a, dupLower, dupHigher, b, c));

        List<Node> topTwo = new Tree(root).rankTopK(2);

        assertIterableEquals(List.of(a, dupHigher), topTwo);
    }
}
