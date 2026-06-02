package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * Create a saved route. {@code path} is the list of [lat, lon] points; if
 * {@code distanceKm} is omitted it is computed from the path (haversine).
 */
@Data
public class CreateRouteRequest {

    @NotBlank(message = "Route name is required")
    private String name;

    /** Optional — computed from the path when not provided. */
    private BigDecimal distanceKm;

    /** Polyline points, each [lat, lon]. */
    private List<List<Double>> path;
}
