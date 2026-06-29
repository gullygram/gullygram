package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateHuddleRequest;
import com.gullygram.backend.dto.response.AuthorView;
import com.gullygram.backend.dto.response.HuddleResponse;
import com.gullygram.backend.dto.response.HuddleParticipantResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.entity.Notification;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class HuddleService {

    private final HuddleRepository huddleRepository;
    private final HuddleParticipantRepository huddleParticipantRepository;
    private final UserRepository userRepository;
    private final AuthorViewService authorViewService;
    private final KarmaService karmaService;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final NotificationService notificationService;
    private final UserProfileRepository userProfileRepository;
    private final PushNotificationService pushNotificationService;
    private final StreakService streakService;
    private final CircleService circleService;
    private final com.gullygram.backend.repository.RouteRepository routeRepository;
    private final com.gullygram.backend.repository.CircleChallengeRepository circleChallengeRepository;
    private final com.gullygram.backend.repository.ChallengeRunLogRepository challengeRunLogRepository;
    private final NudgeService nudgeService;
    private final com.gullygram.backend.repository.FacilityRepository facilityRepository;
    private final FacilityService facilityService;
    private final com.gullygram.backend.repository.AcademyStaffRepository academyStaffRepository;
    private final AuditService auditService;

    @Transactional
    public HuddleResponse createHuddle(UUID userId, CreateHuddleRequest request) {
        User creator = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (request.getStartTime().isBefore(LocalDateTime.now().minusMinutes(1))) { // 1 min grace for clock drift
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start time must be in the future");
        }

        if (request.getEndTime().isBefore(request.getStartTime()) || request.getEndTime().isEqual(request.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after the start time");
        }

        Circle circle = null;
        if (request.getCircleId() != null) {
            circle = circleRepository.findById(request.getCircleId())
               .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Circle not found"));

            // Only operators (OWNER or ADMIN) can schedule a huddle for a circle.
            // Plain MEMBERs RSVP and check in; the OWNER may delegate operational
            // duties by promoting trusted members to ADMIN. This matches the
            // edit/cancel gate so the create/edit lifecycle stays consistent.
            boolean creatorIsOperator = circleMemberRepository
                    .findByCircleIdAndUserId(circle.getId(), creator.getId())
                    .map(m -> isOperatorRole(m.getRole()))
                    .orElse(false);
            if (!creatorIsOperator) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Only the circle owner or an admin can schedule a huddle for this circle");
            }
        }

        // Resolve optional per-huddle host. Must be a member of the circle
        // (when the huddle belongs to a circle) — prevents promoting outsiders.
        User host = null;
        if (request.getHostUserId() != null) {
            host = userRepository.findById(request.getHostUserId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Host user not found"));
            if (circle != null && !circleMemberRepository.existsByCircleIdAndUserId(circle.getId(), host.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Host must be a member of the circle");
            }
        }

        com.gullygram.backend.entity.Route route = null;
        if (request.getRouteId() != null) {
            route = routeRepository.findById(request.getRouteId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found"));
        }

        com.gullygram.backend.entity.Facility facility = null;
        if (request.getFacilityId() != null) {
            facility = facilityRepository.findById(request.getFacilityId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
            if (!facilityService.isSlotFree(facility.getId(), request.getStartTime(), request.getEndTime())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That facility slot is already booked");
            }
        }

        Huddle huddle = Huddle.builder()
                .creator(creator)
                .circle(circle)
                .host(host)
                .route(route)
                .facility(facility)
                .title(request.getTitle())
                .description(request.getDescription())
                .lat(request.getLat())
                .lon(request.getLon())
                // .geohash() // TODO: Add GeoHash util if needed
                .locationName(request.getLocationName())
                .photoUrl(request.getPhotoUrl())
                .externalLink(request.getExternalLink())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .maxParticipants(request.getMaxParticipants())
                .genderFilter(request.getGenderFilter())
                .entryFee(request.getEntryFee() != null ? request.getEntryFee() : java.math.BigDecimal.ZERO)
                .status(Huddle.HuddleStatus.OPEN)
                .build();

        huddle = huddleRepository.save(huddle);

        // Reserve the facility slot for this session (conflict was pre-checked above).
        if (facility != null) {
            facilityService.reserveForHuddle(facility, huddle);
        }

        // Creator automatically joins
        joinHuddle(huddle.getId(), userId);

        // Broadcast to nearby users (within 10km)
        List<UserProfile> nearbyUsers = userProfileRepository.findUsersNearLocation(request.getLat(), request.getLon(), 10.0);
        for (UserProfile profile : nearbyUsers) {
            if (!profile.getUserId().equals(userId)) {
                String message = "New Huddle nearby: " + huddle.getTitle() + " is starting at " +
                        huddle.getStartTime().toLocalTime().toString();
                notificationService.createNotification(
                        profile.getUserId(),
                        Notification.NotificationType.HUDDLE_NEARBY,
                        userId,
                        "Huddle",
                        huddle.getId(),
                        message
                );
            }
        }

        // Notify all circle members when a huddle is created inside a circle
        final Huddle savedHuddle = huddle;
        if (circle != null) {
            String creatorAlias = creator.getProfile() != null ? creator.getProfile().getAlias() : "Someone";
            String pushTitle = "New run scheduled in " + circle.getName();
            String pushBody = creatorAlias + " scheduled \"" + savedHuddle.getTitle() + "\" — tap to RSVP";
            String inAppMessage = creatorAlias + " scheduled a new huddle: \"" + savedHuddle.getTitle() + "\" in " + circle.getName();
            Map<String, String> data = Map.of(
                    "type", "HUDDLE_CREATED",
                    "huddleId", savedHuddle.getId().toString(),
                    "circleId", circle.getId().toString()
            );
            circleMemberRepository.findByCircleId(circle.getId()).stream()
                    .filter(m -> !m.getUser().getId().equals(userId))
                    .forEach(m -> {
                        UUID memberId = m.getUser().getId();
                        // In-app notification (bell icon)
                        notificationService.createNotification(
                                memberId,
                                Notification.NotificationType.HUDDLE_CREATED,
                                userId,
                                "Huddle",
                                savedHuddle.getId(),
                                inAppMessage
                        );
                        // FCM push (native devices)
                        pushNotificationService.sendPushToUser(memberId, pushTitle, pushBody, data);
                    });
            log.info("Notified circle {} members for huddle {}", circle.getId(), huddle.getId());
        }

        return convertToResponse(huddle, userId, request.getLat(), request.getLon());
    }

    @Transactional(readOnly = true)
    public HuddleResponse getHuddleById(UUID huddleId, UUID currentUserId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));
        return convertToResponse(huddle, currentUserId, huddle.getLat(), huddle.getLon());
    }

    /** All huddles for a circle (any status), newest first — for the circle's huddle history. */
    @Transactional(readOnly = true)
    public List<HuddleResponse> getCircleHuddles(UUID circleId, UUID currentUserId) {
        return huddleRepository.findByCircleId(circleId).stream()
                .map(h -> convertToResponse(h, currentUserId, h.getLat(), h.getLon()))
                .collect(Collectors.toList());
    }

    @Transactional
    public HuddleResponse updateHuddle(UUID huddleId, UUID userId, com.gullygram.backend.dto.request.UpdateHuddleRequest request) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        boolean isCreator = huddle.getCreator().getId().equals(userId);
        boolean isHost = huddle.getHost() != null && huddle.getHost().getId().equals(userId);
        boolean isCircleOperator = huddle.getCircle() != null &&
                circleMemberRepository.findByCircleIdAndUserId(huddle.getCircle().getId(), userId)
                        .map(m -> isOperatorRole(m.getRole()))
                        .orElse(false);

        if (!isCreator && !isHost && !isCircleOperator) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the huddle creator, host, or a circle owner/admin can edit this huddle");
        }

        if (huddle.getStatus() != Huddle.HuddleStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only open huddles can be edited");
        }

        if (request.getStartTime().isBefore(LocalDateTime.now().minusMinutes(1))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start time cannot be in the past");
        }

        if (request.getEndTime().isBefore(request.getStartTime()) || request.getEndTime().isEqual(request.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after the start time");
        }

        boolean timeOrLocationChanged = !huddle.getStartTime().equals(request.getStartTime()) 
                                     || (request.getLocationName() != null && !request.getLocationName().equals(huddle.getLocationName()));

        huddle.setTitle(request.getTitle());
        huddle.setDescription(request.getDescription());
        huddle.setStartTime(request.getStartTime());
        huddle.setEndTime(request.getEndTime());
        huddle.setLocationName(request.getLocationName());
        huddle.setMaxParticipants(request.getMaxParticipants());
        huddle.setGenderFilter(request.getGenderFilter());

        if (request.getPhotoUrl() != null) {
            huddle.setPhotoUrl(request.getPhotoUrl());
        }
        huddle.setExternalLink(request.getExternalLink());
        if (request.getEntryFee() != null) {
            huddle.setEntryFee(request.getEntryFee());
        }

        huddle = huddleRepository.save(huddle);

        // Keep the venue reservation in sync with the new time/facility (DEF-02/05):
        // release the old slot, re-check and reserve the new one (409 rolls the whole edit back).
        java.util.UUID currentFacilityId = huddle.getFacility() != null ? huddle.getFacility().getId() : null;
        java.util.UUID targetFacilityId = request.getFacilityId() != null ? request.getFacilityId() : currentFacilityId;
        if (timeOrLocationChanged || !java.util.Objects.equals(targetFacilityId, currentFacilityId)) {
            facilityService.releaseHuddleBooking(huddleId);
            if (targetFacilityId != null) {
                com.gullygram.backend.entity.Facility fac = facilityRepository.findById(targetFacilityId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
                if (!facilityService.reserveForHuddle(fac, huddle)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "That venue is already booked for the new time");
                }
                huddle.setFacility(fac);
            } else {
                huddle.setFacility(null);
            }
            huddle = huddleRepository.save(huddle);
        }

        if (timeOrLocationChanged) {
            auditService.log(academyIdOf(huddle), userId, "CLASS_RESCHEDULE", "huddle", huddleId, "Rescheduled “" + huddle.getTitle() + "”");
            for (HuddleParticipant hp : huddleParticipantRepository.findByHuddleId(huddleId)) {
                if (hp.getUser().getId().equals(userId) || hp.getStatus() != HuddleParticipant.ParticipantStatus.JOINED) continue;
                nudgeService.notifyMemberOrGuardian(hp.getUser(),
                        Notification.NotificationType.HUDDLE_UPDATE,
                        "🔄 Class rescheduled",
                        "“" + huddle.getTitle() + "” has a new time.",
                        "huddle", huddle.getId());
            }
        }

        // Keep lat/lon same as before. If editing location implies pinning, we could update lat/lon but we leave it out for simplicity unless user requests.
        return convertToResponse(huddle, userId, huddle.getLat(), huddle.getLon());
    }

    @Transactional
    public void joinHuddle(UUID huddleId, UUID userId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));
        
        if (huddle.getStatus() != Huddle.HuddleStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Huddle is not open");
        }

        // Circle membership gate. Non-members joining a FREE + public circle's huddle
        // are auto-joined into the circle (this is what makes the WhatsApp share-link
        // funnel work — a recipient RSVPs and lands inside the circle in one tap).
        // Paid or private circles keep the hard 403: auto-join must never bypass payment.
        if (huddle.getCircle() != null) {
            Circle circle = huddle.getCircle();
            boolean isMember = circleMemberRepository.existsByCircleIdAndUserId(circle.getId(), userId);
            if (!isMember) {
                boolean isFree = circle.getPricePerMonth() == null
                        || circle.getPricePerMonth().compareTo(BigDecimal.ZERO) == 0;
                if (circle.isPublic() && isFree) {
                    User joiningUser = userRepository.findById(userId)
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
                    circleService.joinCircle(joiningUser, circle.getId());
                    log.info("Auto-joined user {} into free public circle {} via huddle RSVP", userId, circle.getId());
                } else {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "You must be a member of the circle to join this huddle");
                }
            }
        }

        long participantCount = huddleParticipantRepository.countByHuddleIdAndStatus(huddleId, HuddleParticipant.ParticipantStatus.JOINED);
        if (participantCount >= huddle.getMaxParticipants()) {
             // Check if already joined to avoid error on idempotent retry
            boolean alreadyJoined = huddleParticipantRepository.existsByHuddleIdAndUserIdAndStatus(huddleId, userId, HuddleParticipant.ParticipantStatus.JOINED);
            if (!alreadyJoined) {
                // If full and not joined, mark as FULL (optional logic)
                huddle.setStatus(Huddle.HuddleStatus.FULL);
                huddleRepository.save(huddle);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Huddle is full");
            }
        }
        
        // TODO: Gender check logic here (requires User gender field)

        log.info("EXTREME_DEBUG: Joining huddle {} for user {}", huddleId, userId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId)
                .ifPresentOrElse(
                        participant -> {
                            log.info("EXTREME_DEBUG: User {} already has a participant record with status {}", userId, participant.getStatus());
                            if (participant.getStatus() != HuddleParticipant.ParticipantStatus.JOINED) {
                                participant.setStatus(HuddleParticipant.ParticipantStatus.JOINED);
                                huddleParticipantRepository.save(participant);
                                log.info("EXTREME_DEBUG: Updated participant status to JOINED for user {}", userId);
                            }
                        },
                        () -> {
                            log.info("EXTREME_DEBUG: Creating new JOINED participant for user {}", userId);
                            HuddleParticipant newParticipant = HuddleParticipant.builder()
                                    .huddle(huddle)
                                    .user(user)
                                    .status(HuddleParticipant.ParticipantStatus.JOINED)
                                    .build();
                            huddleParticipantRepository.save(newParticipant);
                            log.info("EXTREME_DEBUG: New participant saved for user {}", userId);
                        }
                );
                
        // RSVP counts as a streak-qualifying action. Swallow failures — streak
        // is a nice-to-have and must never break the primary join flow.
        try { streakService.tick(userId); }
        catch (Exception e) { log.warn("Streak tick failed for user {} on join: {}", userId, e.getMessage()); }

        // Check if we hit capacity AFTER this join
        long newCount = huddleParticipantRepository.countByHuddleIdAndStatus(huddleId, HuddleParticipant.ParticipantStatus.JOINED);
        if (newCount >= huddle.getMaxParticipants() && huddle.getStatus() == Huddle.HuddleStatus.OPEN) {
             huddle.setStatus(Huddle.HuddleStatus.FULL);
             huddleRepository.save(huddle);
             log.info("EXTREME_DEBUG: Huddle {} is now FULL", huddleId);
        }

        // Push notify circle members that someone new joined
        if (huddle.getCircle() != null) {
            String joinerAlias = user.getProfile() != null ? user.getProfile().getAlias() : "Someone";
            String pushTitle = huddle.getCircle().getName() + " — " + newCount + " joining";
            String pushBody = joinerAlias + " just joined \"" + huddle.getTitle() + "\"";
            Map<String, String> data = Map.of(
                    "type", "HUDDLE_JOIN",
                    "huddleId", huddleId.toString(),
                    "circleId", huddle.getCircle().getId().toString()
            );
            circleMemberRepository.findByCircleId(huddle.getCircle().getId()).stream()
                    .map(m -> m.getUser().getId())
                    .filter(memberId -> !memberId.equals(userId))
                    .forEach(memberId -> pushNotificationService.sendPushToUser(memberId, pushTitle, pushBody, data));
        }
    }
    
    @Transactional
    public void leaveHuddle(UUID huddleId, UUID userId) {
         HuddleParticipant participant = huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not joined"));
         
         participant.setStatus(HuddleParticipant.ParticipantStatus.LEFT);
         huddleParticipantRepository.save(participant);
         
         // If creator leaves, cancel huddle? Or transfer? For now, keep it open or implement cancel.
         // Simplified: If creator leaves, cancel.
         Huddle huddle = participant.getHuddle();
         if (huddle.getCreator().getId().equals(userId)) {
             huddle.setStatus(Huddle.HuddleStatus.CANCELLED);
             huddleRepository.save(huddle);
         } else {
             // If huddle was full, reopen it
             if (huddle.getStatus() == Huddle.HuddleStatus.FULL) {
                 huddle.setStatus(Huddle.HuddleStatus.OPEN);
                 huddleRepository.save(huddle);
             }
         }
    }

    @Transactional
    public void completeHuddle(UUID huddleId, UUID userId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        boolean isCreator = huddle.getCreator().getId().equals(userId);
        boolean isCircleAdmin = huddle.getCircle() != null && circleMemberRepository
                .findByCircleIdAndUserId(huddle.getCircle().getId(), userId)
                .map(m -> m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.OWNER
                        || m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN)
                .orElse(false);
        if (!isCreator && !isCircleAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the creator or circle owner/admin can complete the huddle");
        }

        if (huddle.getStatus() == Huddle.HuddleStatus.COMPLETED || huddle.getStatus() == Huddle.HuddleStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Huddle is already closed");
        }

        huddle.setStatus(Huddle.HuddleStatus.COMPLETED);
        huddleRepository.save(huddle);

        // Trigger Karma Calculation
        karmaService.processHuddleCompletion(huddleId);

        // After-action report notification (in-app + push)
        notifyHuddleCompleted(huddle);
    }

    @Transactional
    public void cancelHuddle(UUID huddleId, UUID userId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        // Only creator can cancel
        if (!huddle.getCreator().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the creator can cancel this huddle");
        }

        // Can only cancel OPEN huddles
        if (huddle.getStatus() != Huddle.HuddleStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                "Cannot cancel a huddle that is not in OPEN status. Current status: " + huddle.getStatus());
        }

        huddle.setStatus(Huddle.HuddleStatus.CANCELLED);
        huddleRepository.save(huddle);

        // Free the court so the slot is bookable again.
        try { facilityService.releaseHuddleBooking(huddleId); } catch (Exception e) { log.warn("Facility release on cancel failed: {}", e.getMessage()); }
        auditService.log(academyIdOf(huddle), userId, "CLASS_CANCEL", "huddle", huddleId, "Cancelled “" + huddle.getTitle() + "”");

        // Tell everyone enrolled (managed kids → their parent).
        for (HuddleParticipant hp : huddleParticipantRepository.findByHuddleId(huddleId)) {
            if (hp.getStatus() != HuddleParticipant.ParticipantStatus.JOINED) continue;
            if (hp.getUser().getId().equals(userId)) continue;
            nudgeService.notifyMemberOrGuardian(hp.getUser(),
                    com.gullygram.backend.entity.Notification.NotificationType.HUDDLE_UPDATE,
                    "❌ Class cancelled",
                    "“" + huddle.getTitle() + "” has been cancelled.",
                    "huddle", huddleId);
        }
        log.info("Huddle {} cancelled by creator {}", huddleId, userId);
    }

    @Transactional(readOnly = true)
    public List<HuddleResponse> getNearbyHuddles(UUID userId, double lat, double lon, double radiusKm) {
        List<Huddle> huddles = huddleRepository.findNearbyOpenHuddles(lat, lon, radiusKm);
        return huddles.stream()
                .map(h -> convertToResponse(h, userId, lat, lon))
                .collect(Collectors.toList());
    }

    private HuddleResponse convertToResponse(Huddle huddle, UUID currentUserId, double requestLat, double requestLon) {
        AuthorView creatorView = authorViewService.buildAuthorView(currentUserId, huddle.getCreator());
        long currentParticipants = huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED);
        long checkedInCount = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddle.getId());
        boolean isJoined = huddleParticipantRepository.existsByHuddleIdAndUserIdAndStatus(huddle.getId(), currentUserId, HuddleParticipant.ParticipantStatus.JOINED);
        
        log.info("Converting Huddle {} for user {}: participants={}, isJoined={}", 
                huddle.getId(), currentUserId, currentParticipants, isJoined);
        
        // Calculate distance relative to the requested lat/lon from the Feed Service Context
        double distance = calculateDistanceInternal(requestLat, requestLon, huddle.getLat(), huddle.getLon());
        
        return HuddleResponse.builder()
                .id(huddle.getId())
                .creator(creatorView)
                .title(huddle.getTitle())
                .description(huddle.getDescription())
                .lat(huddle.getLat())
                .lon(huddle.getLon())
                .locationName(huddle.getLocationName())
                .photoUrl(huddle.getPhotoUrl())
                .externalLink(huddle.getExternalLink())
                .startTime(huddle.getStartTime())
                .endTime(huddle.getEndTime())
                .status(huddle.getStatus())
                .maxParticipants(huddle.getMaxParticipants())
                .distanceKm(distance)
                .currentParticipants((int) currentParticipants)
                .checkedInCount((int) checkedInCount)
                .genderFilter(huddle.getGenderFilter())
                .isJoined(isJoined)
                .createdAt(huddle.getCreatedAt())
                .circleId(huddle.getCircle() != null ? huddle.getCircle().getId() : null)
                .circleName(huddle.getCircle() != null ? huddle.getCircle().getName() : null)
                .circleOwnerId(huddle.getCircle() != null
                        ? circleMemberRepository.findByCircleId(huddle.getCircle().getId()).stream()
                                .filter(m -> m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.OWNER)
                                .map(m -> m.getUser().getId())
                                .findFirst().orElse(null)
                        : null)
                .viewerIsCircleAdminOrOwner(currentUserId != null && huddle.getCircle() != null &&
                        circleMemberRepository.findByCircleIdAndUserId(huddle.getCircle().getId(), currentUserId)
                                .map(m -> m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.OWNER
                                        || m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN)
                                .orElse(false))
                .routeId(huddle.getRoute() != null ? huddle.getRoute().getId() : null)
                .routeName(huddle.getRoute() != null ? huddle.getRoute().getName() : null)
                .routeDistanceKm(huddle.getRoute() != null ? huddle.getRoute().getDistanceKm() : null)
                .routePath(huddle.getRoute() != null ? huddle.getRoute().getPath() : null)
                .hostId(huddle.getHost() != null ? huddle.getHost().getId() : null)
                .hostAlias(huddle.getHost() != null && huddle.getHost().getProfile() != null
                        ? huddle.getHost().getProfile().getAlias()
                        : null)
                .entryFee(huddle.getEntryFee())
                .build();
    }
    
    @Transactional(readOnly = true)
    public List<HuddleParticipantResponse> getParticipants(UUID huddleId) {
        return huddleParticipantRepository.findByHuddleId(huddleId).stream()
                .filter(p -> p.getStatus() == HuddleParticipant.ParticipantStatus.JOINED)
                .map(p -> HuddleParticipantResponse.builder()
                        .userId(p.getUser().getId())
                        .alias(p.getUser().getProfile() != null ? p.getUser().getProfile().getAlias() : "Unknown")
                        .realName(p.getUser().getProfile() != null ? p.getUser().getProfile().getRealName() : null)
                        .avatarUrl(p.getUser().getProfile() != null ? p.getUser().getProfile().getAvatarUrlAlias() : null)
                        .checkedIn(Boolean.TRUE.equals(p.getCheckedIn()))
                        .managed(p.getUser().isManaged())
                        .build())
                .collect(java.util.stream.Collectors.toList());
    }

    private double calculateDistanceInternal(double lat1, double lon1, double lat2, double lon2) {
        // Quick Haversine
        if ((lat1 == lat2) && (lon1 == lon2)) return 0;
        double theta = lon1 - lon2;
        double dist = Math.sin(Math.toRadians(lat1)) * Math.sin(Math.toRadians(lat2)) + 
                      Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.cos(Math.toRadians(theta));
        dist = Math.acos(dist);
        dist = Math.toDegrees(dist);
        dist = dist * 60 * 1.1515;
        dist = dist * 1.609344; // in Kilometers
        return dist;
    }

    /**
     * Runs every 15 minutes. Finds huddles starting in the 50–70 min window and sends a
     * reminder push to all JOINED participants. The window is 20 min wide so consecutive
     * 15-min ticks overlap (no participant misses their T-1h nudge); cadence is 15 min
     * instead of 5 so Neon Postgres can scale to zero between ticks.
     */
    @Scheduled(fixedDelay = 900_000)
    @Transactional
    public void sendHuddleReminders() {
        LocalDateTime windowStart = LocalDateTime.now().plusMinutes(50);
        LocalDateTime windowEnd = LocalDateTime.now().plusMinutes(70);
        List<Huddle> upcoming = huddleRepository.findAll().stream()
                .filter(h -> h.getStatus() == Huddle.HuddleStatus.OPEN || h.getStatus() == Huddle.HuddleStatus.FULL)
                .filter(h -> h.getStartTime().isAfter(windowStart) && h.getStartTime().isBefore(windowEnd))
                .collect(Collectors.toList());

        for (Huddle huddle : upcoming) {
            long count = huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED);
            String pushTitle = "Your run starts in 1 hour!";
            String pushBody = "\"" + huddle.getTitle() + "\" — " + count + " people joining. See you there!";
            Map<String, String> data = Map.of(
                    "type", "HUDDLE_REMINDER",
                    "huddleId", huddle.getId().toString()
            );
            huddleParticipantRepository.findByHuddleId(huddle.getId()).stream()
                    .filter(p -> p.getStatus() == HuddleParticipant.ParticipantStatus.JOINED)
                    .map(p -> p.getUser().getId())
                    .forEach(uid -> pushNotificationService.sendPushToUser(uid, pushTitle, pushBody, data));
            log.info("Sent 1-hour reminder for huddle {}", huddle.getId());
        }
    }

    @Transactional(readOnly = true)
    public com.gullygram.backend.dto.ProofStatsDto getRecentStats(double lat, double lon, double radiusKm) {
        List<Huddle> allHuddles = huddleRepository.findAll(); // Optimization needed for production
        
        List<Huddle> recentCompleted = allHuddles.stream()
                .filter(h -> h.getStatus() == Huddle.HuddleStatus.COMPLETED)
                .filter(h -> h.getEndTime().isAfter(LocalDateTime.now().minusDays(7)))
                .filter(h -> calculateDistanceInternal(lat, lon, h.getLat(), h.getLon()) <= radiusKm)
                .collect(Collectors.toList());

        int huddlesCount = recentCompleted.size();
        
        // Count total participants in these completed huddles
        int peopleCount = recentCompleted.stream()
                .mapToInt(h -> (int) huddleParticipantRepository.countByHuddleIdAndStatus(h.getId(), HuddleParticipant.ParticipantStatus.JOINED))
                .sum();
        
        // Find top activity by frequency
        String topActivity = recentCompleted.stream()
                .map(Huddle::getTitle) 
                .collect(Collectors.groupingBy(s -> s, Collectors.counting()))
                .entrySet().stream()
                .max(java.util.Map.Entry.comparingByValue())
                .map(java.util.Map.Entry::getKey)
                .orElse("Community Events");

        return com.gullygram.backend.dto.ProofStatsDto.builder()
                .huddlesCompletedLast7Days(huddlesCount)
                .peopleCoordinated(peopleCount)
                .activeCirclesNearby(0) // Will be filled by CircleService
                .topActivity(topActivity)
                .build();
    }

    // ── QR CHECK-IN ──

    @Transactional
    public com.gullygram.backend.dto.response.QRResponse generateQR(UUID huddleId, UUID userId) {
        return generateQR(huddleId, userId, false);
    }

    @Transactional
    public com.gullygram.backend.dto.response.QRResponse generateQR(UUID huddleId, UUID userId, boolean force) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        if (!isHuddleAdmin(huddle, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the huddle creator or circle owner can generate the check-in QR");
        }

        LocalDateTime now = LocalDateTime.now(java.time.ZoneOffset.UTC);
        if (!force && huddle.getQrToken() != null && huddle.getQrExpiresAt() != null && huddle.getQrExpiresAt().isAfter(now)) {
            return buildQRResponse(huddle);
        }

        huddle.setQrToken(UUID.randomUUID().toString().replace("-", ""));
        huddle.setQrExpiresAt(now.plusMinutes(15));
        huddleRepository.save(huddle);
        return buildQRResponse(huddle);
    }

    @Transactional
    public com.gullygram.backend.dto.response.CheckInResponse checkIn(UUID huddleId, UUID userId, String token) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        LocalDateTime now = LocalDateTime.now(java.time.ZoneOffset.UTC);
        if (huddle.getQrToken() == null || !huddle.getQrToken().equals(token)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid QR code");
        }
        if (huddle.getQrExpiresAt() == null || huddle.getQrExpiresAt().isBefore(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "QR code has expired — ask the owner to refresh");
        }

        HuddleParticipant participant = huddleParticipantRepository
                .findByHuddleIdAndUserId(huddleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "You must join the huddle before checking in"));

        if (participant.getStatus() != HuddleParticipant.ParticipantStatus.JOINED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not an active participant");
        }

        if (Boolean.TRUE.equals(participant.getCheckedIn())) {
            long total = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId);
            int currentStreak = userRepository.findById(userId)
                    .map(u -> u.getStreakCount() == null ? 0 : u.getStreakCount())
                    .orElse(0);
            return com.gullygram.backend.dto.response.CheckInResponse.builder()
                    .arrivalPosition((int) total)
                    .totalCheckedIn((int) total)
                    .checkedInAt(participant.getCheckedInAt())
                    .streakDays(currentStreak)
                    .build();
        }

        participant.setCheckedIn(true);
        participant.setCheckedInAt(now);
        huddleParticipantRepository.save(participant);

        // Check-in is the strongest streak-qualifying action (it proves the
        // user physically attended). Failures don't block the response.
        int streakAfter = 1;
        try { streakAfter = streakService.tick(userId); }
        catch (Exception e) { log.warn("Streak tick failed for user {} on check-in: {}", userId, e.getMessage()); }

        // A trial member burns one trial session per attended session. Once the
        // allowance runs out they drop to TRIAL_EXPIRED and get a pay nudge.
        try { trackTrialSessionUsage(huddle, userId); }
        catch (Exception e) { log.warn("Trial-session tracking failed for user {}: {}", userId, e.getMessage()); }

        long checkedInCount = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId);

        return com.gullygram.backend.dto.response.CheckInResponse.builder()
                .arrivalPosition((int) checkedInCount)
                .totalCheckedIn((int) checkedInCount)
                .checkedInAt(now)
                .streakDays(streakAfter)
                .build();
    }

    /**
     * Coach roster check-in for a managed child (kids have no app/QR): the coach
     * (huddle operator) taps the kid present. Reuses the check-in internals
     * (streak tick, trial usage) and notifies the kid's parent.
     */
    @Transactional
    public com.gullygram.backend.dto.response.CheckInResponse markChildPresent(
            UUID coachUserId, UUID huddleId, UUID childUserId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));
        if (!isHuddleAdmin(huddle, coachUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can mark attendance");
        }
        User child = userRepository.findById(childUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Child not found"));

        HuddleParticipant participant = presentOne(huddle, child);

        long count = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId);
        return com.gullygram.backend.dto.response.CheckInResponse.builder()
                .arrivalPosition((int) count).totalCheckedIn((int) count)
                .checkedInAt(participant.getCheckedInAt())
                .streakDays(child.getStreakCount() != null ? child.getStreakCount() : 0)
                .build();
    }

    /** Upsert a present check-in for one member and notify the parent (once). */
    private HuddleParticipant presentOne(Huddle huddle, User child) {
        LocalDateTime now = LocalDateTime.now(java.time.ZoneOffset.UTC);
        HuddleParticipant participant = huddleParticipantRepository
                .findByHuddleIdAndUserId(huddle.getId(), child.getId())
                .orElseGet(() -> HuddleParticipant.builder()
                        .huddle(huddle).user(child)
                        .status(HuddleParticipant.ParticipantStatus.JOINED)
                        .build());

        boolean already = Boolean.TRUE.equals(participant.getCheckedIn());
        participant.setStatus(HuddleParticipant.ParticipantStatus.JOINED);
        participant.setCheckedIn(true);
        if (participant.getCheckedInAt() == null) participant.setCheckedInAt(now);
        huddleParticipantRepository.save(participant);

        if (!already) {
            try { streakService.tick(child.getId()); } catch (Exception ignored) {}
            try { trackTrialSessionUsage(huddle, child.getId()); } catch (Exception ignored) {}
            String kid = child.getProfile() != null ? child.getProfile().getRealName() : "Your child";
            nudgeService.notifyMemberOrGuardian(child,
                    com.gullygram.backend.entity.Notification.NotificationType.CHILD_CHECKED_IN,
                    "✅ Checked in",
                    kid + " checked in to " + huddle.getTitle(),
                    "huddle", huddle.getId());
        }
        return participant;
    }

    /** Coach marks every batch member present in one tap. Returns the new checked-in total. */
    @Transactional
    public com.gullygram.backend.dto.response.CheckInResponse markAllPresent(UUID coachUserId, UUID huddleId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));
        if (!isHuddleAdmin(huddle, coachUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can mark attendance");
        }
        if (huddle.getCircle() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a batch session");
        }
        for (com.gullygram.backend.entity.CircleMember m : circleMemberRepository.findByCircleId(huddle.getCircle().getId())) {
            if (m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER && m.getUser() != null) {
                presentOne(huddle, m.getUser());
            }
        }
        long count = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId);
        return com.gullygram.backend.dto.response.CheckInResponse.builder()
                .arrivalPosition((int) count).totalCheckedIn((int) count).build();
    }

    /** Coach flips a member back to absent (e.g. tapped by mistake, or marked-all then a no-show). */
    @Transactional
    public com.gullygram.backend.dto.response.CheckInResponse markChildAbsent(
            UUID coachUserId, UUID huddleId, UUID childUserId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));
        if (!isHuddleAdmin(huddle, coachUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can mark attendance");
        }
        huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, childUserId).ifPresent(p -> {
            p.setCheckedIn(false);
            p.setCheckedInAt(null);
            huddleParticipantRepository.save(p);
        });
        long count = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId);
        return com.gullygram.backend.dto.response.CheckInResponse.builder()
                .totalCheckedIn((int) count).build();
    }

    /** All of today's OPEN sessions across the batches a coach operates, with live attendance. */
    @Transactional(readOnly = true)
    public List<TodaySession> getTodaySessionsForCoach(UUID coachUserId) {
        User coach = userRepository.findById(coachUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        List<UUID> circleIds = circleMemberRepository.findByUser(coach).stream()
                .filter(m -> m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.OWNER
                        || m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN)
                .map(m -> m.getCircle().getId())
                .collect(java.util.stream.Collectors.toList());
        if (circleIds.isEmpty()) return java.util.List.of();

        LocalDateTime from = java.time.LocalDate.now().atStartOfDay();
        LocalDateTime to = from.plusDays(1);
        List<TodaySession> out = new java.util.ArrayList<>();
        for (Huddle h : huddleRepository.findByCirclesAndStartBetween(circleIds, from, to)) {
            long present = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(h.getId());
            long total = circleMemberRepository.findByCircleId(h.getCircle().getId()).stream()
                    .filter(m -> m.getRole() == com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER)
                    .count();
            out.add(new TodaySession(h.getId(), h.getTitle(),
                    h.getCircle().getId(), h.getCircle().getName(),
                    h.getStartTime(), (int) present, (int) total));
        }
        return out;
    }

    public record TodaySession(UUID huddleId, String title, UUID circleId, String batchName,
                               LocalDateTime startTime, int present, int total) {}

    public com.gullygram.backend.dto.response.QRResponse getCheckinStatus(UUID huddleId, UUID userId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        if (!isHuddleAdmin(huddle, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the huddle creator or circle owner can view check-in status");
        }

        return buildQRResponse(huddle);
    }

    /**
     * Burns one trial session for a TRIAL member checking into a paid circle's
     * huddle. When the allowance is exhausted the member drops to TRIAL_EXPIRED
     * and receives a push nudging them to pay.
     */
    private void trackTrialSessionUsage(Huddle huddle, UUID userId) {
        Circle circle = huddle.getCircle();
        if (circle == null || !circle.isPaid()) return;

        var memberOpt = circleMemberRepository.findByCircleIdAndUserId(circle.getId(), userId);
        if (memberOpt.isEmpty()) return;
        com.gullygram.backend.entity.CircleMember member = memberOpt.get();
        if (member.getSubscriptionStatus() != com.gullygram.backend.entity.CircleMember.SubscriptionStatus.TRIAL) {
            return;
        }

        int used = (member.getTrialSessionsUsed() == null ? 0 : member.getTrialSessionsUsed()) + 1;
        member.setTrialSessionsUsed(used);

        int allowed = circle.getTrialSessionsAllowed() == null ? 1 : circle.getTrialSessionsAllowed();
        if (used >= allowed) {
            member.setSubscriptionStatus(
                    com.gullygram.backend.entity.CircleMember.SubscriptionStatus.TRIAL_EXPIRED);
            pushNotificationService.sendPushToUser(userId,
                    "Loved " + circle.getName() + "? 🎉",
                    "Your free trial is done. Pay ₹" + circle.getPricePerMonth().intValue()
                            + " to keep your spot and unlock the community.",
                    java.util.Map.of("type", "CIRCLE_TRIAL_EXPIRED",
                            "circleId", circle.getId().toString()));
        }
        circleMemberRepository.save(member);
    }

    private UUID academyIdOf(Huddle huddle) {
        return huddle.getCircle() != null && huddle.getCircle().getAcademy() != null
                ? huddle.getCircle().getAcademy().getId() : null;
    }

    private boolean isHuddleAdmin(Huddle huddle, UUID userId) {
        if (huddle.getCreator().getId().equals(userId)) return true;
        if (huddle.getHost() != null && huddle.getHost().getId().equals(userId)) return true;
        if (huddle.getCircle() == null) return false;
        boolean circleOperator = circleMemberRepository.findByCircleId(huddle.getCircle().getId()).stream()
                .anyMatch(m -> m.getUser().getId().equals(userId) && isOperatorRole(m.getRole()));
        if (circleOperator) return true;
        // Any coach/manager of the batch's academy can run its sessions (backup/substitute coach).
        if (huddle.getCircle().getAcademy() != null) {
            return academyStaffRepository
                    .findByAcademyIdAndUserId(huddle.getCircle().getAcademy().getId(), userId)
                    .isPresent();
        }
        return false;
    }

    /**
     * Roles that grant operational rights on circle huddles (edit, QR generation,
     * recap recipient, etc). OWNER and ADMIN are treated identically here so
     * absentee owners can hand off day-to-day management without losing
     * founder status.
     */
    private static boolean isOperatorRole(com.gullygram.backend.entity.CircleMember.CircleRole role) {
        return role == com.gullygram.backend.entity.CircleMember.CircleRole.OWNER
                || role == com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN;
    }

    private com.gullygram.backend.dto.response.QRResponse buildQRResponse(Huddle huddle) {
        long checkedIn = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddle.getId());
        long total = huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED);
        return com.gullygram.backend.dto.response.QRResponse.builder()
                .token(huddle.getQrToken())
                .expiresAt(huddle.getQrExpiresAt())
                .checkedInCount((int) checkedIn)
                .totalParticipants((int) total)
                .build();
    }

    // ── AFTER-ACTION REPORT ──

    @Transactional(readOnly = true)
    public com.gullygram.backend.dto.response.HuddleReportResponse getHuddleReport(UUID huddleId, UUID userId) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        if (huddle.getStatus() != Huddle.HuddleStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Report is available after the huddle ends");
        }

        boolean viewerIsAdmin = isHuddleAdmin(huddle, userId);

        List<HuddleParticipant> joined = huddleParticipantRepository.findByHuddleId(huddleId).stream()
                .filter(p -> p.getStatus() == HuddleParticipant.ParticipantStatus.JOINED)
                .collect(Collectors.toList());

        List<HuddleParticipant> checkedIn = joined.stream()
                .filter(p -> Boolean.TRUE.equals(p.getCheckedIn()))
                .sorted(java.util.Comparator.comparing(
                        HuddleParticipant::getCheckedInAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .collect(Collectors.toList());

        List<com.gullygram.backend.dto.response.HuddleReportResponse.Attendee> attendees =
                new java.util.ArrayList<>();
        for (int i = 0; i < checkedIn.size(); i++) {
            attendees.add(toAttendee(checkedIn.get(i), i + 1));
        }

        java.util.Set<UUID> checkedInUserIds = checkedIn.stream()
                .map(p -> p.getUser().getId())
                .collect(Collectors.toSet());

        List<com.gullygram.backend.dto.response.HuddleReportResponse.Attendee> noShows;
        if (viewerIsAdmin) {
            noShows = joined.stream()
                    .filter(p -> !checkedInUserIds.contains(p.getUser().getId()))
                    .map(p -> toAttendee(p, null))
                    .collect(Collectors.toList());
        } else {
            noShows = java.util.Collections.emptyList();
        }

        boolean viewerCheckedIn = false;
        Integer viewerArrivalPosition = null;
        for (int i = 0; i < checkedIn.size(); i++) {
            if (checkedIn.get(i).getUser().getId().equals(userId)) {
                viewerCheckedIn = true;
                viewerArrivalPosition = i + 1;
                break;
            }
        }

        int totalJoined = joined.size();
        int totalCheckedIn = checkedIn.size();
        int attendanceRatePercent = totalJoined == 0 ? 0
                : (int) Math.round(100.0 * totalCheckedIn / totalJoined);

        return com.gullygram.backend.dto.response.HuddleReportResponse.builder()
                .huddleId(huddle.getId())
                .title(huddle.getTitle())
                .circleName(huddle.getCircle() != null ? huddle.getCircle().getName() : null)
                .locationName(huddle.getLocationName())
                .startTime(huddle.getStartTime())
                .endTime(huddle.getEndTime())
                .totalJoined(totalJoined)
                .totalCheckedIn(totalCheckedIn)
                .attendanceRatePercent(attendanceRatePercent)
                .attendees(attendees)
                .noShows(noShows)
                .viewerIsAdmin(viewerIsAdmin)
                .viewerCheckedIn(viewerCheckedIn)
                .viewerArrivalPosition(viewerArrivalPosition)
                .streakDays(1)
                .karmaAwarded(null)
                .build();
    }

    private com.gullygram.backend.dto.response.HuddleReportResponse.Attendee toAttendee(
            HuddleParticipant p, Integer arrivalPosition) {
        UserProfile profile = p.getUser().getProfile();
        return com.gullygram.backend.dto.response.HuddleReportResponse.Attendee.builder()
                .userId(p.getUser().getId())
                .alias(profile != null ? profile.getAlias() : "Unknown")
                .realName(profile != null ? profile.getRealName() : null)
                .managed(p.getUser().isManaged())
                .avatarUrl(profile != null ? profile.getAvatarUrlAlias() : null)
                .checkedInAt(p.getCheckedInAt())
                .arrivalPosition(arrivalPosition)
                .runDistanceKm(p.getRunDistanceKm())
                .runDurationSeconds(p.getRunDurationSeconds())
                .runPaceSecondsPerKm(p.getRunPaceSecondsPerKm())
                .runSource(p.getRunSource() != null ? p.getRunSource().name() : null)
                .build();
    }

    /**
     * Auto-credit a completed session's route distance to every checked-in
     * attendee — coach-defined distance + QR attendance = verified, no self-report.
     * Idempotent via {@code routeCredited}. Feeds the distance leaderboard, and
     * the circle's active challenge (as a non-flagged ROUTE run) when one exists.
     */
    private void creditRouteToAttendees(Huddle huddle) {
        if (huddle.getRoute() == null || huddle.getCircle() == null) return;
        java.math.BigDecimal dist = huddle.getRoute().getDistanceKm();
        if (dist == null || dist.signum() <= 0) return;

        var activeChallenge = circleChallengeRepository
                .findFirstByCircleIdAndStatusOrderByStartDateDesc(
                        huddle.getCircle().getId(),
                        com.gullygram.backend.entity.CircleChallenge.Status.ACTIVE)
                .orElse(null);

        for (HuddleParticipant p : huddleParticipantRepository.findByHuddleId(huddle.getId())) {
            if (Boolean.TRUE.equals(p.getRouteCredited())) continue;
            if (!Boolean.TRUE.equals(p.getCheckedIn())) continue;

            p.setRunDistanceKm(dist);
            p.setRunSource(HuddleParticipant.RunSource.ROUTE_VERIFIED);
            p.setRouteCredited(true);
            huddleParticipantRepository.save(p);

            if (activeChallenge != null) {
                challengeRunLogRepository.save(com.gullygram.backend.entity.ChallengeRunLog.builder()
                        .challenge(activeChallenge).user(p.getUser())
                        .distanceKm(dist).source("ROUTE").flagged(false).build());
            }
        }
    }

    /**
     * Sends the "huddle ended — your report is ready" notification (in-app + push, via
     * {@link NotificationService#createNotification}) to the creator and every JOINED
     * participant. Idempotency across re-runs is not enforced — call once per completion.
     */
    @Transactional
    public void notifyHuddleCompleted(Huddle huddle) {
        creditRouteToAttendees(huddle);

        UUID creatorId = huddle.getCreator().getId();
        String title = huddle.getTitle();

        java.util.LinkedHashSet<UUID> recipients = new java.util.LinkedHashSet<>();
        recipients.add(creatorId);
        // The per-huddle host (if set, distinct from creator) is the operational
        // owner of this huddle and must receive the after-action report.
        if (huddle.getHost() != null) {
            recipients.add(huddle.getHost().getId());
        }
        // Circle owners AND admins both manage the circle's operational life,
        // so both receive the recap. Absentee-owner / co-host scenario relies
        // on this so the active manager is never left out.
        if (huddle.getCircle() != null) {
            circleMemberRepository.findByCircleId(huddle.getCircle().getId()).stream()
                    .filter(m -> isOperatorRole(m.getRole()))
                    .map(m -> m.getUser().getId())
                    .forEach(recipients::add);
        }
        huddleParticipantRepository.findByHuddleId(huddle.getId()).stream()
                .filter(p -> p.getStatus() == HuddleParticipant.ParticipantStatus.JOINED)
                .map(p -> p.getUser().getId())
                .forEach(recipients::add);

        for (UUID uid : recipients) {
            String message = uid.equals(creatorId)
                    ? "Your huddle report is ready: \"" + title + "\""
                    : "\"" + title + "\" wrapped up — see who showed up";
            try {
                notificationService.createNotification(
                        uid,
                        Notification.NotificationType.HUDDLE_ENDED,
                        null,
                        "Huddle",
                        huddle.getId(),
                        message
                );
            } catch (Exception e) {
                log.warn("Failed to send HUDDLE_ENDED notification to {} for huddle {}: {}",
                        uid, huddle.getId(), e.getMessage());
            }
        }
        log.info("Sent HUDDLE_ENDED notifications for huddle {} to {} recipient(s)",
                huddle.getId(), recipients.size());
    }
}
