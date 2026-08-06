package com.gullygram.backend.service;

import com.gullygram.backend.dto.FeedItemDto;
import com.gullygram.backend.dto.ProofStatsDto;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.dto.response.CoachFeedDto;
import com.gullygram.backend.dto.response.FeedResponse;
import com.gullygram.backend.dto.response.HuddleResponse;
import com.gullygram.backend.entity.CoachProfile;
import com.gullygram.backend.entity.Society;
import com.gullygram.backend.repository.CoachProfileRepository;
import com.gullygram.backend.repository.SocietyRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedService {

    private final HuddleService huddleService;
    private final CircleService circleService;
    private final UserProfileRepository userProfileRepository;
    private final CoachProfileRepository coachProfileRepository;
    private final SocietyRepository societyRepository;

    @Transactional(readOnly = true)
    public FeedResponse getFeed(UUID userId, Double lat, Double lon, Integer radiusKm, 
                                 Boolean interestBoost, int page, int size) {
        
        // Validation
        if (!GeoUtil.isValidLatitude(lat)) throw new BadRequestException("Invalid latitude");
        if (!GeoUtil.isValidLongitude(lon)) throw new BadRequestException("Invalid longitude");
        if (radiusKm == null || radiusKm <= 0) radiusKm = 10;
        if (radiusKm > 50) radiusKm = 50;

        // Fetch User Interests
        Set<String> userInterests = new HashSet<>();
        if (Boolean.TRUE.equals(interestBoost)) {
            userProfileRepository.findById(userId).ifPresent(p -> 
                p.getInterests().forEach(i -> userInterests.add(i.getName().toLowerCase()))
            );
        }

        // --- LAYER 1: LIVE HUDDLES (The "War Room") ---
        List<HuddleResponse> huddles = huddleService.getNearbyHuddles(userId, lat, lon, radiusKm);

        // --- LAYER 2: RECURRING CONTINUITY ---
        List<CircleResponse> circles = circleService.findRecurringNearby(lat, lon, Double.valueOf(radiusKm));

        // --- LAYER 3: COACHES IN NEARBY SOCIETIES ---
        List<CoachFeedDto> coaches = getNearbyCoaches(lat, lon, radiusKm);

        // --- LAYER 4: PROOF OF LIFE (Fallback) ---
        ProofStatsDto proofStats = huddleService.getRecentStats(lat, lon, radiusKm);

        // --- MERGE & RANK ---
        List<FeedItemDto> items = new ArrayList<>();

        // Add Huddles (Urgency Score)
        for (HuddleResponse h : huddles) {
            double score = calculateHuddleUrgency(h, lat, lon, userInterests);
            items.add(FeedItemDto.builder()
                    .type(FeedItemDto.FeedItemType.HUDDLE)
                    .score(score)
                    .payload(h)
                    .build());
        }

        // Add Circles (Continuity Score)
        for (CircleResponse c : circles) {
            double score = 40.0; // Base score for recurring
            // Boost if circle name matches interest
            if (userInterests.stream().anyMatch(i -> c.getName().toLowerCase().contains(i))) {
                score += 40.0;
            }
            items.add(FeedItemDto.builder()
                    .type(FeedItemDto.FeedItemType.CIRCLE_recurr)
                    .score(score)
                    .payload(c)
                    .build());
        }

        // Add Coaches (Discovery Score)
        for (CoachFeedDto coach : coaches) {
            double score = 25.0; // Base score for coaches
            // Boost if coach teaches sports matching interests
            if (userInterests.stream().anyMatch(i -> coach.getSports().stream()
                    .anyMatch(sport -> sport.toLowerCase().contains(i)))) {
                score += 35.0;
            }
            items.add(FeedItemDto.builder()
                    .type(FeedItemDto.FeedItemType.COACH)
                    .score(score)
                    .payload(coach)
                    .build());
        }

        // Add Proof (Only if few items)
        if (items.size() < 5) {
            items.add(FeedItemDto.builder()
                    .type(FeedItemDto.FeedItemType.PROOF_OF_LIFE)
                    .score(10.0) // Always at bottom
                    .payload(proofStats)
                    .build());
        }

        // Sort by Score DESC
        items.sort(Comparator.comparingDouble(FeedItemDto::getScore).reversed());

        // Pagination
        int start = page * size;
        int end = Math.min(start + size, items.size());
        List<FeedItemDto> pagedItems;
        if (start >= items.size()) {
            pagedItems = new ArrayList<>();
        } else {
            pagedItems = items.subList(start, end);
        }

        return FeedResponse.builder()
                .items(pagedItems)
                .currentPage(page)
                .pageSize(size)
                .totalElements(items.size())
                .totalPages((int) Math.ceil((double) items.size() / size))
                .hasNext(end < items.size())
                .hasPrevious(page > 0)
                .build();
    }

    private double calculateHuddleUrgency(HuddleResponse huddle, double userLat, double userLon, Set<String> interests) {
        // Base Score logic:
        // 0-40: Normal / Far / Future
        // 50+: Highlighted
        // 100+: Critical / Super Relevant

        double score = 0.0;

        // 1. Time Component (Max 60 pts)
        long minutesToStart = ChronoUnit.MINUTES.between(LocalDateTime.now(), huddle.getStartTime());
        if (minutesToStart < 0) {
            score += 40; // Happening NOW
        } else if (minutesToStart < 60) {
            // Urgent: Starts in < 1h
            score += (60 - minutesToStart); // +1 pt per minute closer
        } else if (minutesToStart < 12 * 60) {
            score += 10; // Today
        } else {
            score += 0; // Future
        }

        // 2. Proximity Component (Max 30 pts)
        if (huddle.getLat() != null && huddle.getLon() != null) {
             double dist = GeoUtil.calculateDistance(userLat, userLon, huddle.getLat(), huddle.getLon());
             if (dist < 2.0) score += 30; // Very close
             else if (dist < 5.0) score += 10; // Nearby
        }

        // 3. Interest Match (Max 50 pts)
        String titleLower = huddle.getTitle().toLowerCase();
        boolean matches = interests.stream().anyMatch(titleLower::contains);
        if (matches) {
            score += 50;
        }

        return score;
    }

    private List<CoachFeedDto> getNearbyCoaches(Double userLat, Double userLon, Integer radiusKm) {
        // Get all coaches with their societies
        List<CoachProfile> allCoaches = coachProfileRepository.findAll();
        List<CoachFeedDto> result = new ArrayList<>();
        Set<String> seenCoaches = new HashSet<>(); // Track unique coach-society pairs

        for (CoachProfile coach : allCoaches) {
            // Get societies this coach is assigned to
            for (Society society : coach.getSocieties()) {
                String key = coach.getId() + "-" + society.getId();
                if (seenCoaches.contains(key)) continue;
                seenCoaches.add(key);

                // Get sports taught by this coach in this specific society
                List<String> sports = coach.getTaggedSports().stream()
                    .filter(s -> s.getSociety() != null && society.getId().equals(s.getSociety().getId()))
                    .map(s -> s.getName())
                    .distinct()
                    .collect(Collectors.toList());

                // Include coach even if no sports assigned yet
                double estimatedDistance = radiusKm; // Within search radius
                result.add(CoachFeedDto.from(coach, society, sports, estimatedDistance));
            }
        }

        return result;
    }
}
