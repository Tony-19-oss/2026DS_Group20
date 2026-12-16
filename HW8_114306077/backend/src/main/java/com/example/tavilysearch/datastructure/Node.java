package com.example.tavilysearch.datastructure;

import java.util.ArrayList;
import java.util.List;

import com.example.tavilysearch.model.Keyword;

public class Node {

    private String name;
    private String url;
    private double sum;
    private double strategyCategoryBonus;
    private double commercialPenalty;
    private double timeMultiplier = 1.0;
    private List<Node> children = new ArrayList<>();
    private List<Keyword> keywords = new ArrayList<>();

    public Node() {
    }

    public Node(String name, String url) {
        this.name = name;
        this.url = url;
    }

    public double calculateSum() {
        double total = 0.0;
        total += strategyCategoryBonus;
        total += commercialPenalty;
        if (keywords != null) {
            for (Keyword keyword : keywords) {
                if (keyword != null) {
                    total += keyword.getScore();
                }
            }
        }
        if (children != null) {
            for (Node child : children) {
                if (child != null) {
                    total += child.calculateSum() * 0.5;
                }
            }
        }
        this.sum = total * timeMultiplier;
        return this.sum;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public double getSum() {
        return sum;
    }

    public void setSum(double sum) {
        this.sum = sum;
    }

    public double getStrategyCategoryBonus() {
        return strategyCategoryBonus;
    }

    public void setStrategyCategoryBonus(double strategyCategoryBonus) {
        this.strategyCategoryBonus = strategyCategoryBonus;
    }

    public double getCommercialPenalty() {
        return commercialPenalty;
    }

    public void setCommercialPenalty(double commercialPenalty) {
        this.commercialPenalty = commercialPenalty;
    }

    public double getTimeMultiplier() {
        return timeMultiplier;
    }

    public void setTimeMultiplier(double timeMultiplier) {
        this.timeMultiplier = timeMultiplier;
    }

    public List<Node> getChildren() {
        return children;
    }

    public void setChildren(List<Node> children) {
        this.children = children;
    }

    public List<Keyword> getKeywords() {
        return keywords;
    }

    public void setKeywords(List<Keyword> keywords) {
        this.keywords = keywords;
    }
}
