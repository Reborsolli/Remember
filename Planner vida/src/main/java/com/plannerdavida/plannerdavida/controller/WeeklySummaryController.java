package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.service.UserService;
import com.plannerdavida.plannerdavida.service.WeeklySummaryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/summary")
public class WeeklySummaryController {
    private final WeeklySummaryService summaries;
    private final UserService users;

    public WeeklySummaryController(WeeklySummaryService summaries, UserService users) {
        this.summaries = summaries;
        this.users = users;
    }

    @GetMapping("/weekly")
    public WeeklySummaryService.WeeklySummary weekly(
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to
    ) {
        Long userId = users.defaultUser().getId();
        if (from == null && to == null) return summaries.latest(userId);
        return summaries.summarize(userId, from, to);
    }
}
