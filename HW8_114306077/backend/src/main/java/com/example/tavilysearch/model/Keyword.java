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

    public double getScore() {
        return (titleCount * 3.0 + bodyCount * 1.0) * weight;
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
