package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class RouteResponse {
    private UUID id;
    private String name;
    private BigDecimal distanceKm;
    private List<List<Double>> path;
    private Double startLat;
    private Double startLon;
}
