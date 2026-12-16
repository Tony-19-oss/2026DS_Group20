package com.example.tavilysearch.pattern;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tavilysearch.datastructure.Node;

@Component
public class ViewControl {

    private static final int MAX_QUERY_LENGTH = 200;

    private Facade facade;
    private AbstractCommand currentCommand;

    public ViewControl(Facade facade) {
        this.facade = facade;
    }

    public List<Node> handleSearchRequest(String keyword, String versionDate) {
        String query = validateKeyword(keyword);
        String normalizedVersionDate = validateVersionDate(versionDate);
        currentCommand = new SearchKeywordCommand(query, normalizedVersionDate, facade);
        return currentCommand.execute();
    }

    public boolean isKnownKeyword(String keyword) {
        return facade.isKnownKeyword(keyword);
    }

    private String validateKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new InvalidSearchRequestException("請輸入搜尋關鍵字。");
        }
        String query = keyword.trim();
        if (query.length() > MAX_QUERY_LENGTH
                || query.chars().anyMatch(Character::isISOControl)
                || query.codePoints().noneMatch(Character::isLetterOrDigit)) {
            throw new InvalidSearchRequestException("搜尋關鍵字無效，請輸入 1 至 200 個有效字元。");
        }
        return query;
    }

    private String validateVersionDate(String versionDate) {
        if (versionDate == null || versionDate.isBlank()) {
            return null;
        }
        String date = versionDate.trim();
        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException exception) {
            throw new InvalidSearchRequestException("日期格式無效，請使用 YYYY-MM-DD。", exception);
        }
        return date;
    }
}
