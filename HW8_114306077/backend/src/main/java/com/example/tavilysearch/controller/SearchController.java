package com.example.tavilysearch.controller;

import com.example.tavilysearch.datastructure.Node;
import com.example.tavilysearch.pattern.ViewControl;
import com.example.tavilysearch.service.SearchException;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class SearchController {

    private final ViewControl viewControl;

    public SearchController(ViewControl viewControl) {
        this.viewControl = viewControl;
    }

    @GetMapping("/")
    public String search(
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "afterDate", required = false) String afterDate,
            Model model) {
        String normalizedQuery = query == null ? "" : query.trim();
        String normalizedAfterDate = afterDate == null || afterDate.isBlank()
                ? ""
                : afterDate.trim();
        model.addAttribute("query", normalizedQuery);
        model.addAttribute("afterDate", normalizedAfterDate);
        model.addAttribute("results", List.of());
        model.addAttribute("searched", false);

        if (query != null) {
            try {
                List<Node> results = viewControl.handleSearchRequest(normalizedQuery, normalizedAfterDate);
                model.addAttribute("results", results);
                model.addAttribute("searched", true);
                if (results.isEmpty()) {
                    model.addAttribute("popupMessage", "目前沒有找到戰術資料，請更換關鍵字或版本再試一次。");
                }
            } catch (IllegalArgumentException | SearchException | IllegalStateException exception) {
                String message = exception.getMessage() == null || exception.getMessage().isBlank()
                        ? "搜尋暫時無法完成，請稍後再試。"
                        : exception.getMessage();
                model.addAttribute("error", message);
                model.addAttribute("popupMessage", message);
            }
        }

        return "index";
    }
}
