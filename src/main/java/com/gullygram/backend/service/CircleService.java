package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CircleService {

    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final MessageService messageService;

    @Transactional
    public CircleResponse createCircle(User user, CreateCircleRequest request) {
        if (circleRepository.existsByName(request.getName())) {
            throw new IllegalArgumentException("Circle with name " + request.getName() + " already exists");
        }

        Circle circle = Circle.builder()
                .name(request.getName())
                .description(request.getDescription())
                .isPublic(request.isPublic())
                .pricePerMonth(request.getPricePerMonth())
                .lat(request.getLat())
                .lon(request.getLon())
                .geohash(GeoUtil.generateGeohash(request.getLat(), request.getLon()))
                .createdBy(user)
                .build();

        circle = circleRepository.save(circle);

        // Add creator as OWNER
        CircleMember member = CircleMember.builder()
                .circle(circle)
                .user(user)
                .role(CircleMember.CircleRole.OWNER)
                .subscriptionStatus(CircleMember.SubscriptionStatus.ACTIVE)
                .build();

        circleMemberRepository.save(member);

        return mapToResponse(circle);
    }

    @Transactional(readOnly = true)
    public CircleResponse getCircleById(UUID circleId) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));
        return mapToResponse(circle);
    }

    @Transactional
    public void joinCircle(User user, UUID circleId) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));

        if (!circle.isPublic()) {
            throw new IllegalArgumentException("Cannot join a private circle directly");
        }

        if (circleMemberRepository.findByCircleIdAndUserId(circleId, user.getId()).isPresent()) {
            throw new IllegalArgumentException("User is already a member of this circle");
        }

        CircleMember member = CircleMember.builder()
                .circle(circle)
                .user(user)
                .role(CircleMember.CircleRole.MEMBER)
                .subscriptionStatus(CircleMember.SubscriptionStatus.FREE) // Default to free for now
                .build();

        circleMemberRepository.save(member);
    }

    @Transactional
    public int broadcastToMembers(User sender, UUID circleId, String content) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Circle not found"));

        // Authorization check: sender must be OWNER or ADMIN
        CircleMember senderMembership = circleMemberRepository
                .findByCircleIdAndUserId(circleId, sender.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "You are not a member of this circle"));

        if (senderMembership.getRole() != CircleMember.CircleRole.OWNER && senderMembership.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Only Owner or Admin can broadcast");
        }

        // Fetch all members
        List<CircleMember> members = circleMemberRepository.findByCircleId(circleId);
        int count = 0;
        for (CircleMember member : members) {
            // Skip sender
            if (!member.getUser().getId().equals(sender.getId())) {
                messageService.sendMessageImplicit(sender.getId(), member.getUser().getId(), content);
                count++;
            }
        }
        return count;
    }
    
    @Transactional(readOnly = true)
    public List<CircleResponse> getMyCircles(User user) {
        List<CircleMember> memberships = circleMemberRepository.findByUser(user);
        return memberships.stream()
                .map(CircleMember::getCircle)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CircleResponse> getCirclesNearMe(Double lat, Double lon, Double radiusKm) {
        // Simple implementation: Find all and filter. 
        // Production: Use Geohash or PostGIS repository method.
        List<Circle> allCircles = circleRepository.findAll();
        return allCircles.stream()
                .filter(circle -> GeoUtil.calculateDistance(lat, lon, circle.getLat(), circle.getLon()) <= radiusKm)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private CircleResponse mapToResponse(Circle circle) {
        return CircleResponse.builder()
                .id(circle.getId())
                .name(circle.getName())
                .description(circle.getDescription())
                .isPublic(circle.isPublic())
                .bannerUrl(circle.getBannerUrl())
                .pricePerMonth(circle.getPricePerMonth())
                .lat(circle.getLat())
                .lon(circle.getLon())
                .geohash(circle.getGeohash())
                .createdBy(circle.getCreatedBy().getId()) // prevent lazy loading exception
                .createdAt(circle.getCreatedAt())
                .updatedAt(circle.getUpdatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<CircleResponse> findRecurringNearby(Double lat, Double lon, Double radiusKm) {
        // In real LCOS, we filter by 'Recurring' schedules as well. 
        // For MVP, we assume all circles are recurring if they exist.
        List<Circle> allCircles = circleRepository.findAll();
        
        return allCircles.stream()
                .filter(circle -> GeoUtil.calculateDistance(lat, lon, circle.getLat(), circle.getLon()) <= radiusKm)
                // TODO: Add logic to check if they have upcoming events or "Active" status
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public CircleResponse toggleVisibility(User user, UUID circleId, boolean isPublic) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));

        // Only OWNER can toggle visibility
        CircleMember membership = circleMemberRepository
                .findByCircleIdAndUserId(circleId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("You are not a member of this circle"));

        if (membership.getRole() != CircleMember.CircleRole.OWNER) {
            throw new IllegalArgumentException("Only the circle owner can change visibility");
        }

        circle.setPublic(isPublic);
        circle = circleRepository.save(circle);
        return mapToResponse(circle);
    }
}
