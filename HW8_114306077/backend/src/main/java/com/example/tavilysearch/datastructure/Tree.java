package com.example.tavilysearch.datastructure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public class Tree {

    private Node root;
    private List<Node> rankList = new ArrayList<>();

    public Tree() {
    }

    public Tree(Node root) {
        this.root = root;
    }

    public void postOrderTraverse(Node node) {
        if (node == null) {
            return;
        }
        if (node.getChildren() != null) {
            for (Node child : node.getChildren()) {
                postOrderTraverse(child);
            }
        }
        if (node != root) {
            rankList.add(node);
        }
    }

    public List<Node> rank() {
        rankList.clear();
        postOrderTraverse(root);
        rankList.sort(Comparator.comparingDouble(Node::getSum).reversed());
        rankList = deduplicateByUrl(rankList);
        return rankList;
    }

    /**
     * 使用 Min-Heap（PriorityQueue）取出分數最高且 URL 不重複的前 K 筆結果。
     * 時間複雜度：O(N log K)，比全排序 O(N log N) 更適合只取前幾名的搜尋引擎。
     */
    public List<Node> rankTopK(int k) {
        rankList.clear();
        if (k <= 0) {
            return rankList;
        }
        postOrderTraverse(root);

        // 先以 HashMap 在 O(N) 內依 URL 去重，只保留同網址分數最高的節點
        Map<String, Node> bestByUrl = new HashMap<>();
        List<Node> withoutUrl = new ArrayList<>();
        for (Node node : rankList) {
            String url = normalizeUrl(node.getUrl());
            if (url.isEmpty()) {
                withoutUrl.add(node);
            } else {
                bestByUrl.merge(url, node, (existing, candidate) ->
                        candidate.getSum() > existing.getSum() ? candidate : existing);
            }
        }

        // 以大小為 K 的 Min-Heap（PriorityQueue）取出前 K 名：O(N log K)
        PriorityQueue<Node> minHeap = new PriorityQueue<>(
                k,
                Comparator.comparingDouble(Node::getSum));
        for (Node node : bestByUrl.values()) {
            offerTopK(minHeap, node, k);
        }
        for (Node node : withoutUrl) {
            offerTopK(minHeap, node, k);
        }

        List<Node> topK = new ArrayList<>(minHeap.size());
        while (!minHeap.isEmpty()) {
            topK.add(minHeap.poll());
        }
        Collections.reverse(topK);
        rankList = topK;
        return rankList;
    }

    private void offerTopK(PriorityQueue<Node> minHeap, Node node, int k) {
        if (minHeap.size() < k) {
            minHeap.offer(node);
        } else if (node.getSum() > minHeap.peek().getSum()) {
            minHeap.poll();
            minHeap.offer(node);
        }
    }

    private List<Node> deduplicateByUrl(List<Node> nodes) {
        Set<String> seenUrls = new HashSet<>();
        List<Node> unique = new ArrayList<>();
        for (Node node : nodes) {
            String url = normalizeUrl(node.getUrl());
            if (url.isEmpty() || seenUrls.add(url)) {
                unique.add(node);
            }
        }
        return unique;
    }

    private String normalizeUrl(String rawUrl) {
        return rawUrl == null ? "" : rawUrl.trim().toLowerCase(Locale.ROOT);
    }

    public Node getRoot() {
        return root;
    }

    public void setRoot(Node root) {
        this.root = root;
    }

    public List<Node> getRankList() {
        return rankList;
    }

    public void setRankList(List<Node> rankList) {
        this.rankList = rankList == null ? new ArrayList<>() : rankList;
    }
}
