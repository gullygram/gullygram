package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.response.CircleBroadcastResponse;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleBroadcast;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.CircleMoment;
import com.gullygram.backend.entity.Academy;
import com.gullygram.backend.entity.Program;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.AcademyRepository;
import com.gullygram.backend.repository.CircleBroadcastRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleMomentRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.ProgramRepository;
import com.gullygram.backend.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CircleService {

    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final MessageService messageService;
    private final CircleBroadcastRepository circleBroadcastRepository;
    private final CircleMomentRepository circleMomentRepository;
    private final PushNotificationService pushNotificationService;
    private final HuddleParticipantRepository huddleParticipantRepository;
    private final AcademyRepository academyRepository;
    private final ProgramRepository programRepository;
    private final com.gullygram.backend.repository.AcademyStaffRepository academyStaffRepository;

    @Transactional
    public CircleResponse createCircle(User user, CreateCircleRequest request) {
        if (circleRepository.existsByName(request.getName())) {
            throw new IllegalArgumentException("Circle with name " + request.getName() + " already exists");
        }

        java.math.BigDecimal price = request.getPricePerMonth() != null
                ? request.getPricePerMonth() : java.math.BigDecimal.ZERO;
        boolean paid = price.compareTo(java.math.BigDecimal.ZERO) > 0;

        // When the batch belongs to an academy, missing payout/WhatsApp details
        // are inherited from the academy so individual batches need not repeat them.
        Academy academy = null;
        Program program = null;
        if (request.getAcademyId() != null) {
            academy = academyRepository.findById(request.getAcademyId())
                    .orElseThrow(() -> new IllegalArgumentException("Academy not found"));
            if (request.getProgramId() != null) {
                program = programRepository.findById(request.getProgramId())
                        .orElseThrow(() -> new IllegalArgumentException("Program not found"));
            }
        }

        String whatsapp = firstNonBlank(request.getCoachWhatsappNumber(),
                academy != null ? academy.getDefaultWhatsappNumber() : null);
        String bankHolder = firstNonBlank(request.getCoachBankAccountHolder(),
                academy != null ? academy.getBankAccountHolder() : null);
        String bankNumber = firstNonBlank(request.getCoachBankAccountNumber(),
                academy != null ? academy.getBankAccountNumber() : null);
        String bankIfsc = firstNonBlank(request.getCoachBankIfsc(),
                academy != null ? academy.getBankIfsc() : null);

        if (paid) {
            if (whatsapp == null) {
                throw new IllegalArgumentException("A paid circle needs a coach WhatsApp number");
            }
            if (bankNumber == null || bankIfsc == null) {
                throw new IllegalArgumentException("A paid circle needs bank payout details");
            }
        }
        int trialAllowed = request.getTrialSessionsAllowed() == null ? 1
                : Math.max(0, Math.min(3, request.getTrialSessionsAllowed()));

        Circle circle = Circle.builder()
                .name(request.getName())
                .description(request.getDescription())
                .isPublic(request.isPublic())
                .pricePerMonth(price)
                .coachWhatsappNumber(paid ? whatsapp.trim() : null)
                .trialSessionsAllowed(trialAllowed)
                .coachBankAccountHolder(paid ? bankHolder : null)
                .coachBankAccountNumber(paid ? bankNumber : null)
                .coachBankIfsc(paid ? bankIfsc : null)
                .communityInviteUrl(request.getCommunityInviteUrl() == null
                        || request.getCommunityInviteUrl().isBlank()
                        ? null : request.getCommunityInviteUrl().trim())
                .lat(request.getLat())
                .lon(request.getLon())
                .geohash(GeoUtil.generateGeohash(request.getLat(), request.getLon()))
                .createdBy(user)
                .academy(academy)
                .program(program)
                .audience(normalizeAudience(request.getAudience()))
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

        return mapToResponse(circle, user);
    }

    /** KIDS | ADULTS | ALL — defaults to KIDS for a batch with no audience set. */
    private String normalizeAudience(String audience) {
        if (audience == null) return "KIDS";
        String a = audience.trim().toUpperCase();
        return (a.equals("KIDS") || a.equals("ADULTS") || a.equals("ALL")) ? a : "KIDS";
    }

    /** First non-blank of the given values, or null. Used for academy bank inheritance. */
    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    @Transactional(readOnly = true)
    public CircleResponse getCircleById(UUID circleId) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));
        return mapToResponse(circle);
    }

    /**
     * Get circle by ID with membership info for the requesting user.
     */
    @Transactional(readOnly = true)
    public CircleResponse getCircleById(UUID circleId, User user) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));
        return mapToResponse(circle, user);
    }

    @Transactional
    public void joinCircle(User user, UUID circleId) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));

        if (!circle.isPublic()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "Cannot join a private circle directly");
        }

        if (circleMemberRepository.findByCircleIdAndUserId(circleId, user.getId()).isPresent()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "User is already a member of this circle");
        }

        // Paid circle → land in TRIAL. Free circle → permanent FREE.
        CircleMember.SubscriptionStatus status = circle.isPaid()
                ? CircleMember.SubscriptionStatus.TRIAL
                : CircleMember.SubscriptionStatus.FREE;

        CircleMember member = CircleMember.builder()
                .circle(circle)
                .user(user)
                .role(CircleMember.CircleRole.MEMBER)
                .subscriptionStatus(status)
                .build();

        circleMemberRepository.save(member);
    }

    @Transactional
    public int broadcastToMembers(User sender, UUID circleId, String content) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Circle not found"));

        CircleMember senderMembership = circleMemberRepository
                .findByCircleIdAndUserId(circleId, sender.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "You are not a member of this circle"));

        if (senderMembership.getRole() != CircleMember.CircleRole.OWNER && senderMembership.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Only Owner or Admin can broadcast");
        }

        // Persist the broadcast for the Circle Detail page
        CircleBroadcast broadcast = CircleBroadcast.builder()
                .circle(circle)
                .sender(sender)
                .content(content)
                .build();
        circleBroadcastRepository.save(broadcast);

        List<CircleMember> members = circleMemberRepository.findByCircleId(circleId);
        int count = 0;
        for (CircleMember member : members) {
            if (!member.getUser().getId().equals(sender.getId())) {
                messageService.sendMessageImplicit(sender.getId(), member.getUser().getId(), content);
                count++;
            }
        }
        return count;
    }

    @Transactional(readOnly = true)
    public List<CircleBroadcastResponse> getBroadcastHistory(UUID circleId) {
        return circleBroadcastRepository.findByCircleIdOrderByCreatedAtDesc(circleId).stream()
                .map(b -> CircleBroadcastResponse.builder()
                        .id(b.getId())
                        .content(b.getContent())
                        .senderAlias(b.getSender().getProfile() != null ? b.getSender().getProfile().getAlias() : b.getSender().getEmail())
                        .createdAt(b.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<CircleResponse> getMyCircles(User user) {
        List<CircleMember> memberships = circleMemberRepository.findByUser(user);
        return memberships.stream()
                .map(CircleMember::getCircle)
                .map(c -> mapToResponse(c, user))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CircleResponse> getCirclesNearMe(Double lat, Double lon, Double radiusKm) {
        List<Circle> allCircles = circleRepository.findAll();
        return allCircles.stream()
                .filter(circle -> GeoUtil.calculateDistance(lat, lon, circle.getLat(), circle.getLon()) <= radiusKm)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get all members of a circle, returning user profiles with roles.
     */
    @Transactional(readOnly = true)
    public List<CircleMemberResponse> getCircleMembers(UUID circleId) {
        circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));

        List<CircleMember> members = circleMemberRepository.findByCircleId(circleId);
        return members.stream()
                .map(m -> {
                    var profile = m.getUser().getProfile();
                    return CircleMemberResponse.builder()
                        .userId(m.getUser().getId())
                        .alias(profile != null ? profile.getAlias() : null)
                        .realName(profile != null ? profile.getRealName() : null)
                        .role(m.getRole().name())
                        .joinedAt(m.getJoinedAt())
                        .subscriptionStatus(m.getSubscriptionStatus() != null ? m.getSubscriptionStatus().name() : null)
                        .subscriptionExpiresAt(m.getSubscriptionExpiresAt())
                        .build();
                })
                .collect(Collectors.toList());
    }

    private CircleResponse mapToResponse(Circle circle) {
        int memberCount = circleMemberRepository.findByCircleId(circle.getId()).size();
        return CircleResponse.builder()
                .id(circle.getId())
                .name(circle.getName())
                .description(circle.getDescription())
                .isPublic(circle.isPublic())
                .bannerUrl(circle.getBannerUrl())
                .pricePerMonth(circle.getPricePerMonth())
                .paid(circle.isPaid())
                .trialSessionsAllowed(circle.getTrialSessionsAllowed())
                .lat(circle.getLat())
                .lon(circle.getLon())
                .geohash(circle.getGeohash())
                .createdBy(circle.getCreatedBy().getId())
                .createdAt(circle.getCreatedAt())
                .updatedAt(circle.getUpdatedAt())
                .memberCount(memberCount)
                .build();
    }

    private CircleResponse mapToResponse(Circle circle, User user) {
        int memberCount = circleMemberRepository.findByCircleId(circle.getId()).size();
        Optional<CircleMember> membership = circleMemberRepository
                .findByCircleIdAndUserId(circle.getId(), user.getId());

        CircleMember.SubscriptionStatus status = membership
                .map(CircleMember::getSubscriptionStatus).orElse(null);

        // The WhatsApp community link is revealed only after the user has
        // RSVP'd to a huddle (install-leak fix) AND holds an entitled status:
        // FREE, ACTIVE or EXPIRED. TRIAL / TRIAL_EXPIRED stay locked until they pay.
        boolean hasRsvpd = huddleParticipantRepository
                .existsByCircleIdAndUserId(circle.getId(), user.getId());
        boolean statusUnlocksInvite = status == CircleMember.SubscriptionStatus.FREE
                || status == CircleMember.SubscriptionStatus.ACTIVE
                || status == CircleMember.SubscriptionStatus.EXPIRED;
        String inviteUrl = (hasRsvpd && statusUnlocksInvite) ? circle.getCommunityInviteUrl() : null;

        return CircleResponse.builder()
                .id(circle.getId())
                .name(circle.getName())
                .description(circle.getDescription())
                .isPublic(circle.isPublic())
                .bannerUrl(circle.getBannerUrl())
                .pricePerMonth(circle.getPricePerMonth())
                .paid(circle.isPaid())
                .coachWhatsappNumber(membership.isPresent() ? circle.getCoachWhatsappNumber() : null)
                .trialSessionsAllowed(circle.getTrialSessionsAllowed())
                .lat(circle.getLat())
                .lon(circle.getLon())
                .geohash(circle.getGeohash())
                .createdBy(circle.getCreatedBy().getId())
                .createdAt(circle.getCreatedAt())
                .updatedAt(circle.getUpdatedAt())
                .memberCount(memberCount)
                .isMember(membership.isPresent())
                .userRole(membership.map(m -> m.getRole().name()).orElse(null))
                .communityInviteUrl(inviteUrl)
                .subscriptionStatus(status != null ? status.name() : null)
                .trialSessionsUsed(membership.map(CircleMember::getTrialSessionsUsed).orElse(null))
                .subscriptionExpiresAt(membership.map(CircleMember::getSubscriptionExpiresAt).orElse(null))
                .build();
    }

    @Transactional(readOnly = true)
    public List<CircleResponse> findRecurringNearby(Double lat, Double lon, Double radiusKm) {
        List<Circle> allCircles = circleRepository.findAll();
        return allCircles.stream()
                .filter(circle -> GeoUtil.calculateDistance(lat, lon, circle.getLat(), circle.getLon()) <= radiusKm)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public CircleResponse toggleVisibility(User user, UUID circleId, boolean isPublic) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));

        CircleMember membership = circleMemberRepository
                .findByCircleIdAndUserId(circleId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("You are not a member of this circle"));

        if (membership.getRole() != CircleMember.CircleRole.OWNER) {
            throw new IllegalArgumentException("Only the circle owner can change visibility");
        }

        circle.setPublic(isPublic);
        circle = circleRepository.save(circle);
        return mapToResponse(circle, user);
    }

    /**
     * Update the price per month for a circle.
     * Only the circle OWNER can change the price.
     *
     * @param user        the requesting user
     * @param circleId    the circle to update
     * @param pricePerMonth the new price (must be >= 0)
     * @return updated circle response
     */
    @Transactional
    public CircleResponse updatePrice(User user, UUID circleId, java.math.BigDecimal pricePerMonth) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new IllegalArgumentException("Circle not found"));

        CircleMember membership = circleMemberRepository
                .findByCircleIdAndUserId(circleId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("You are not a member of this circle"));

        if (membership.getRole() != CircleMember.CircleRole.OWNER) {
            throw new IllegalArgumentException("Only the circle owner can change the price");
        }

        if (pricePerMonth.compareTo(java.math.BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price cannot be negative");
        }

        circle.setPricePerMonth(pricePerMonth);
        circle = circleRepository.save(circle);
        return mapToResponse(circle, user);
    }

    /**
     * OWNER can promote a MEMBER to ADMIN, or demote an ADMIN back to MEMBER.
     * The OWNER cannot demote themselves; OWNER role cannot be reassigned through
     * this endpoint (a separate "transfer ownership" flow would handle that).
     */
    @Transactional
    public CircleService.CircleMemberResponse updateMemberRole(
            User caller, UUID circleId, UUID targetUserId, String newRoleStr) {
        circleRepository.findById(circleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Circle not found"));

        CircleMember callerMembership = circleMemberRepository
                .findByCircleIdAndUserId(circleId, caller.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "Not a circle member"));

        if (callerMembership.getRole() != CircleMember.CircleRole.OWNER) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Only the OWNER can change member roles");
        }

        CircleMember target = circleMemberRepository
                .findByCircleIdAndUserId(circleId, targetUserId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Member not found in this circle"));

        if (target.getRole() == CircleMember.CircleRole.OWNER) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Cannot change the OWNER's role through this endpoint");
        }

        CircleMember.CircleRole newRole;
        try {
            newRole = CircleMember.CircleRole.valueOf(newRoleStr);
        } catch (Exception e) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid role: " + newRoleStr);
        }
        if (newRole == CircleMember.CircleRole.OWNER) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Use transfer-ownership for OWNER");
        }

        target.setRole(newRole);
        target = circleMemberRepository.save(target);

        var profile = target.getUser().getProfile();
        return CircleMemberResponse.builder()
                .userId(target.getUser().getId())
                .alias(profile != null ? profile.getAlias() : null)
                .realName(profile != null ? profile.getRealName() : null)
                .role(target.getRole().name())
                .joinedAt(target.getJoinedAt())
                .build();
    }

    /** OWNER or ADMIN can set/update the WhatsApp community invite URL. */
    @Transactional
    public CircleResponse setCommunityInviteUrl(User user, UUID circleId, String url) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Circle not found"));

        CircleMember membership = circleMemberRepository
                .findByCircleIdAndUserId(circleId, user.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "Not a circle member"));

        if (membership.getRole() != CircleMember.CircleRole.OWNER
                && membership.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Only OWNER or ADMIN can set the invite URL");
        }

        circle.setCommunityInviteUrl(url == null || url.isBlank() ? null : url.trim());
        circle = circleRepository.save(circle);
        return mapToResponse(circle, user);
    }

    /**
     * Flips a member to ACTIVE for 30 days after a successful Razorpay payment.
     * A renewal extends from the later of "now" or the existing expiry so a
     * member who pays early in their renewal window keeps the unused days.
     * Called by {@link PaymentService} once the payment signature verifies.
     */
    @Transactional
    public void activateCircleSubscription(UUID circleId, UUID userId) {
        CircleMember member = circleMemberRepository
                .findByCircleIdAndUserId(circleId, userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No membership to activate for circle " + circleId));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime base = member.getSubscriptionExpiresAt() != null
                && member.getSubscriptionExpiresAt().isAfter(now)
                ? member.getSubscriptionExpiresAt() : now;

        member.setSubscriptionStatus(CircleMember.SubscriptionStatus.ACTIVE);
        member.setSubscriptionExpiresAt(base.plusDays(30));
        circleMemberRepository.save(member);

        Circle circle = member.getCircle();
        pushNotificationService.sendPushToUser(userId,
                "You're in! 🎉",
                "Welcome to " + circle.getName() + " — your membership is active.",
                Map.of("type", "CIRCLE_SUBSCRIPTION_ACTIVE", "circleId", circleId.toString()));

        UUID ownerId = circle.getCreatedBy().getId();
        if (!ownerId.equals(userId)) {
            pushNotificationService.sendPushToUser(ownerId,
                    "New paid member 💰",
                    "Someone subscribed to " + circle.getName() + ".",
                    Map.of("type", "CIRCLE_SUBSCRIPTION_NEW", "circleId", circleId.toString()));
        }
    }

    /**
     * Coach confirms a UPI/GPay payment they received outside Razorpay (shown to the
     * parent as a QR on the batch roster) and activates the member's subscription —
     * same 30-day activation math as {@link #activateCircleSubscription}, just triggered
     * by the coach instead of a payment-gateway callback.
     */
    @Transactional
    public void markPaymentReceived(User caller, UUID circleId, UUID memberUserId) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Circle not found"));
        if (!isCircleOperator(circle, caller.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Only the coach can confirm a payment");
        }
        activateCircleSubscription(circleId, memberUserId);
    }

    /** OWNER/ADMIN on this specific circle, or any staff member of its academy (substitute coach). */
    private boolean isCircleOperator(Circle circle, UUID userId) {
        boolean circleOperator = circleMemberRepository.findByCircleId(circle.getId()).stream()
                .anyMatch(m -> m.getUser() != null && m.getUser().getId().equals(userId)
                        && (m.getRole() == CircleMember.CircleRole.OWNER || m.getRole() == CircleMember.CircleRole.ADMIN));
        if (circleOperator) return true;
        if (circle.getAcademy() != null) {
            return academyStaffRepository.findByAcademyIdAndUserId(circle.getAcademy().getId(), userId).isPresent();
        }
        return false;
    }

    // ── Circle Moments ──

    @Transactional
    public CircleMomentResponse addMoment(User user, UUID circleId, String imageUrl, String caption) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Circle not found"));

        // Only members can upload
        circleMemberRepository.findByCircleIdAndUserId(circleId, user.getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "You must be a member to upload moments"));

        CircleMoment moment = CircleMoment.builder()
                .circle(circle)
                .uploader(user)
                .imageUrl(imageUrl)
                .caption(caption)
                .build();
        moment = circleMomentRepository.save(moment);

        // Push notify all circle members that a new moment was posted
        String uploaderAlias = user.getProfile() != null ? user.getProfile().getAlias() : "Someone";
        String pushTitle = circle.getName() + " — new photo posted";
        String pushBody = uploaderAlias + " shared a moment from the run";
        Map<String, String> data = Map.of(
                "type", "CIRCLE_MOMENT",
                "circleId", circleId.toString(),
                "momentId", moment.getId().toString()
        );
        circleMemberRepository.findByCircleId(circleId).stream()
                .map(m -> m.getUser().getId())
                .filter(memberId -> !memberId.equals(user.getId()))
                .forEach(memberId -> pushNotificationService.sendPushToUser(memberId, pushTitle, pushBody, data));

        return mapMomentToResponse(moment);
    }

    @Transactional(readOnly = true)
    public List<CircleMomentResponse> getMoments(UUID circleId) {
        return circleMomentRepository.findByCircleIdOrderByCreatedAtDesc(circleId).stream()
                .map(this::mapMomentToResponse)
                .collect(Collectors.toList());
    }

    private CircleMomentResponse mapMomentToResponse(CircleMoment moment) {
        var profile = moment.getUploader().getProfile();
        return CircleMomentResponse.builder()
                .id(moment.getId())
                .imageUrl(moment.getImageUrl())
                .caption(moment.getCaption())
                .uploaderAlias(profile != null ? profile.getAlias() : "Anonymous")
                .uploaderId(moment.getUploader().getId())
                .createdAt(moment.getCreatedAt())
                .build();
    }

    /**
     * Simple DTO for member list responses.
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CircleMemberResponse {
        private UUID userId;
        private String alias;
        private String realName;
        private String role;
        private java.time.LocalDateTime joinedAt;
        private String subscriptionStatus;
        private java.time.LocalDateTime subscriptionExpiresAt;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CircleMomentResponse {
        private UUID id;
        private String imageUrl;
        private String caption;
        private String uploaderAlias;
        private UUID uploaderId;
        private java.time.LocalDateTime createdAt;
    }
}
