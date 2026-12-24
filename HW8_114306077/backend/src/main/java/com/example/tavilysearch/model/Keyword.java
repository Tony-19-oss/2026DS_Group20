package com.example.tavilysearch.model;

public class Keyword {

    private String name;
    private double weight;
    private int titleCount;
    private int bodyCount;

    public Keyword() {
    }

    public Keyword(String name, double weight, int titleCount, int bodyCount) {
        this.name = name;
        this.weight = weight;
        this.titleCount = titleCount;
        this.bodyCount = bodyCount;
    }

    private static final int LINEAR_BODY_LIMIT = 5;

    public double getScore() {
        double effectiveBodyCount = bodyCount <= LINEAR_BODY_LIMIT
                ? bodyCount
                : LINEAR_BODY_LIMIT + Math.log1p(bodyCount - LINEAR_BODY_LIMIT);
        return (titleCount * 3.0 + effectiveBodyCount) * weight;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getWeight() {
        return weight;
    }

    public void setWeight(double weight) {
        this.weight = weight;
    }

    public int getTitleCount() {
        return titleCount;
    }

    public void setTitleCount(int titleCount) {
        this.titleCount = titleCount;
    }

    public int getBodyCount() {
        return bodyCount;
    }

    public void setBodyCount(int bodyCount) {
        this.bodyCount = bodyCount;
    }
}
