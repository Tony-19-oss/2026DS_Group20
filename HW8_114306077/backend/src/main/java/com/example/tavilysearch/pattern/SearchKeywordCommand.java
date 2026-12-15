package com.example.tavilysearch.pattern;

import java.util.List;

import com.example.tavilysearch.datastructure.Node;

public class SearchKeywordCommand extends AbstractCommand {

    private String query;
    private String afterDate;
    private Facade facade;

    public SearchKeywordCommand(String query, String afterDate) {
        this(query, afterDate, Facade.getInstance());
    }

    SearchKeywordCommand(String query, String afterDate, Facade facade) {
        this.query = query;
        this.afterDate = afterDate;
        this.facade = facade;
    }

    @Override
    public List<Node> execute() {
        return facade.executeStrategySearch(query, afterDate);
    }
}
