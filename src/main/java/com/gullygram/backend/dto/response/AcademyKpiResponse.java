package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/** Roll-up numbers for the academy command-deck KPI strip. */
@Data
@Builder
public class AcademyKpiResponse {
    private int activeMembers;
    private BigDecimal monthlyRevenue;   // rupees collected this calendar month
    private int batchCount;
    private int programCount;
    private int coachCount;
}
