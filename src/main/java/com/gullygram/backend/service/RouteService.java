package com.gullygram.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.CreateRouteRequest;
import com.gullygram.backend.dto.response.RouteResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Route;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.RouteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Saved-route library for a circle. */
@Service
@RequiredArgsConstructor
public class RouteService {

    private final RouteRepository routeRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public RouteResponse createRoute(User caller, UUID circleId, CreateRouteRequest req) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Circle not found"));
        requireOperator(circleId, caller);

        List<List<Double>> path = req.getPath();
        BigDecimal distance = req.getDistanceKm();
        if ((distance == null || distance.signum() <= 0) && path != null && path.size() >= 2) {
            distance = BigDecimal.valueOf(pathDistanceKm(path)).setScale(2, RoundingMode.HALF_UP);
        }
        if (distance == null || distance.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide a distance, or a path with at least 2 points");
        }

        String pathJson = null;
        Double startLat = null, startLon = null;
        if (path != null && !path.isEmpty()) {
            try {
                pathJson = objectMapper.writeValueAsString(path);
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid path");
            }
            startLat = path.get(0).get(0);
            startLon = path.get(0).get(1);
        }

        Route route = routeRepository.save(Route.builder()
                .circle(circle).name(req.getName().trim()).distanceKm(distance)
                .path(pathJson).startLat(startLat).startLon(startLon).createdBy(caller).build());
        return mapToResponse(route);
    }

    @Transactional(readOnly = true)
    public List<RouteResponse> listRoutes(UUID circleId) {
        return routeRepository.findByCircleId(circleId).stream()
                .map(this::mapToResponse).collect(Collectors.toList());
    }

    // ── helpers ──

    private void requireOperator(UUID circleId, User caller) {
        CircleMember m = circleMemberRepository.findByCircleIdAndUserId(circleId, caller.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this circle"));
        if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner or an admin can manage routes");
        }
    }

    /** Sum of haversine distances between consecutive [lat,lon] points, in km. */
    static double pathDistanceKm(List<List<Double>> path) {
        double total = 0;
        for (int i = 1; i < path.size(); i++) {
            total += haversineKm(path.get(i - 1).get(0), path.get(i - 1).get(1),
                    path.get(i).get(0), path.get(i).get(1));
        }
        return total;
    }

    private static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private RouteResponse mapToResponse(Route r) {
        List<List<Double>> path = null;
        if (r.getPath() != null && !r.getPath().isBlank()) {
            try {
                path = objectMapper.readValue(r.getPath(), new TypeReference<List<List<Double>>>() {});
            } catch (Exception ignored) { /* leave null on parse error */ }
        }
        return RouteResponse.builder()
                .id(r.getId()).name(r.getName()).distanceKm(r.getDistanceKm())
                .path(path).startLat(r.getStartLat()).startLon(r.getStartLon()).build();
    }
}
