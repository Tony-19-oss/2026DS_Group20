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
    private double snippetFallbackMultiplier = 1.0;
    private double domainAuthorityMultiplier = 1.0;
    private double languageAffinityMultiplier = 1.0;
    private double contentQualityMultiplier = 1.0;
    private double seasonRelevanceBonus;
    private double targetEntityMultiplier = 1.0;
    private double targetTitleBonus;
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
        total += seasonRelevanceBonus;
        total += targetTitleBonus;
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
        if (total == 0.0 && commercialPenalty == 0.0) {
            total = 0.25;
        }
        if (total < 0.0) {
            total = 0.0;
        }
        this.sum = total
                * timeMultiplier
                * snippetFallbackMultiplier
                * domainAuthorityMultiplier
                * languageAffinityMultiplier
                * contentQualityMultiplier
                * targetEntityMultiplier;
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

    public double getSnippetFallbackMultiplier() {
        return snippetFallbackMultiplier;
    }

    public void setSnippetFallbackMultiplier(double snippetFallbackMultiplier) {
        this.snippetFallbackMultiplier = snippetFallbackMultiplier;
    }

    public double getDomainAuthorityMultiplier() {
        return domainAuthorityMultiplier;
    }

    public void setDomainAuthorityMultiplier(double domainAuthorityMultiplier) {
        this.domainAuthorityMultiplier = domainAuthorityMultiplier;
    }

    public double getLanguageAffinityMultiplier() {
        return languageAffinityMultiplier;
    }

    public void setLanguageAffinityMultiplier(double languageAffinityMultiplier) {
        this.languageAffinityMultiplier = languageAffinityMultiplier;
    }

    public void setContentQualityMultiplier(double contentQualityMultiplier) {
        this.contentQualityMultiplier = contentQualityMultiplier;
    }

    public void setSeasonRelevanceBonus(double seasonRelevanceBonus) {
        this.seasonRelevanceBonus = seasonRelevanceBonus;
    }

    public double getTargetEntityMultiplier() {
        return targetEntityMultiplier;
    }

    public void setTargetEntityMultiplier(double targetEntityMultiplier) {
        this.targetEntityMultiplier = targetEntityMultiplier;
    }

    public void setTargetTitleBonus(double targetTitleBonus) {
        this.targetTitleBonus = targetTitleBonus;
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
