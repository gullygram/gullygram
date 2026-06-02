package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CreateRouteRequest;
import com.gullygram.backend.dto.response.RouteResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.RouteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/circles/{circleId}/routes")
@RequiredArgsConstructor
public class RouteController {

    private final RouteService routeService;
    private final CurrentUser currentUser;

    @PostMapping
    public ResponseEntity<RouteResponse> create(
            @PathVariable UUID circleId, @Valid @RequestBody CreateRouteRequest request) {
        return ResponseEntity.ok(routeService.createRoute(currentUser.getCurrentUserEntity(), circleId, request));
    }

    @GetMapping
    public ResponseEntity<List<RouteResponse>> list(@PathVariable UUID circleId) {
        return ResponseEntity.ok(routeService.listRoutes(circleId));
    }
}
