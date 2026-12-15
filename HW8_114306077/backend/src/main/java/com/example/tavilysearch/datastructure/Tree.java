package com.example.tavilysearch.datastructure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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
        return rankList;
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
