package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.UserSummary;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.service.SearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

import java.util.List;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
public class SearchController {

    private final SearchService searchService;

    @GetMapping("/users")
    public ResponseEntity<List<UserSummary>> searchUsers(
            @RequestParam("q") String query,
            @AuthenticationPrincipal UUID userId) {
        
        List<UserSummary> results = searchService.searchUsers(query, userId);
        return ResponseEntity.ok(results);
    }

    @GetMapping("/circles")
    public ResponseEntity<List<Circle>> searchCircles(
            @RequestParam("q") String query,
            @AuthenticationPrincipal UUID userId) {
        
        List<Circle> results = searchService.searchCircles(query, userId);
        return ResponseEntity.ok(results);
    }

    @GetMapping("/huddles")
    public ResponseEntity<List<Huddle>> searchHuddles(
            @RequestParam("q") String query,
            @AuthenticationPrincipal UUID userId) {
        
        List<Huddle> results = searchService.searchHuddles(query, userId);
        return ResponseEntity.ok(results);
    }
}
