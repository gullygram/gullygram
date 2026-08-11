package com.gullygram.backend.service;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RouteServiceTest {

    @Mock private RouteRepository routeRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;

    private RouteService routeService;

    private UUID circleId;
    private User owner;
    private Circle circle;

    @BeforeEach
    void setUp() {
        routeService = new RouteService(routeRepository, circleRepository, circleMemberRepository, new ObjectMapper());
        circleId = UUID.randomUUID();
        owner = User.builder().id(UUID.randomUUID()).build();
        circle = Circle.builder().id(circleId).name("Runners").build();
    }

    @Test
    void haversine_pathDistance_isAboutRight() {
        // ~1 degree of latitude ≈ 111 km
        double km = RouteService.pathDistanceKm(List.of(List.of(12.0, 77.0), List.of(13.0, 77.0)));
        assertTrue(km > 110 && km < 112, "expected ~111 km, got " + km);
    }

    @Test
    void createRoute_computesDistanceFromPath_andStoresStart() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.OWNER).build()));
        when(routeRepository.save(any(Route.class))).thenAnswer(i -> i.getArgument(0));

        CreateRouteRequest req = new CreateRouteRequest();
        req.setName("Lakeside Loop");
        req.setPath(List.of(List.of(12.97, 77.59), List.of(12.98, 77.60), List.of(12.99, 77.59)));

        RouteResponse res = routeService.createRoute(owner, circleId, req);

        assertTrue(res.getDistanceKm().compareTo(BigDecimal.ZERO) > 0, "distance should be computed from path");
        assertEquals(3, res.getPath().size());
        assertEquals(12.97, res.getStartLat());
    }

    @Test
    void createRoute_asMember_isForbidden() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.MEMBER).build()));
        CreateRouteRequest req = new CreateRouteRequest();
        req.setName("x");
        req.setDistanceKm(new BigDecimal("5"));
        assertThrows(ResponseStatusException.class, () -> routeService.createRoute(owner, circleId, req));
    }
}
