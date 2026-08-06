package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CoachRequest;
import com.gullygram.backend.dto.request.CoachSportAssignmentRequest;
import com.gullygram.backend.dto.response.CoachResponse;
import com.gullygram.backend.dto.response.CoachAssignmentResponse;
import com.gullygram.backend.entity.CoachDocument;
import com.gullygram.backend.entity.CoachProfile;
import com.gullygram.backend.entity.SocietySport;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.entity.Society;
import com.gullygram.backend.repository.CoachProfileRepository;
import com.gullygram.backend.repository.SocietyRepository;
import com.gullygram.backend.repository.SocietySportRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Admin CRUD for coaches. Create provisions a full COACH login account
 * (User + UserProfile) plus the coach profile with sports and documents.
 * Delete deactivates the login (soft) — data is kept for future sections.
 */
@Service
@RequiredArgsConstructor
public class CoachAdminService {

    private final CoachProfileRepository coachProfileRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final SocietyRepository societyRepository;
    private final SocietySportRepository societySportRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public Page<CoachResponse> list(String search, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<CoachProfile> profiles = StringUtils.hasText(search)
            ? coachProfileRepository.findByNameContainingIgnoreCase(search.trim(), pageable)
            : coachProfileRepository.findAll(pageable);
        return profiles.map(p -> CoachResponse.from(p, p.getUser()));
    }

    @Transactional(readOnly = true)
    public CoachResponse get(UUID id) {
        CoachProfile profile = find(id);
        return CoachResponse.from(profile, profile.getUser());
    }

    @Transactional
    public CoachResponse create(UUID adminId, CoachRequest request) {
        String email = StringUtils.hasText(request.getEmail())
            ? request.getEmail().trim().toLowerCase() : null;
        if (email == null) {
            throw new BadRequestException("Email is required");
        }
        if (!StringUtils.hasText(request.getPassword())) {
            throw new BadRequestException("Password is required");
        }
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email already registered");
        }

        // Login account — admin shares these credentials with the coach.
        User user = User.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode(request.getPassword()))
            .status(User.UserStatus.ACTIVE)
            .karmaScore(100)
            .accountType(User.AccountType.INDIVIDUAL)
            .role(User.Role.COACH)
            .emailVerified(true)
            .build();
        user = userRepository.save(user);

        UserProfile userProfile = UserProfile.builder()
            .user(user)
            .alias(authService.generateUniqueAlias(email.substring(0, email.indexOf('@'))))
            .realName(request.getName().trim())
            .defaultRadiusKm(10)
            .build();
        userProfileRepository.save(userProfile);

        CoachProfile profile = CoachProfile.builder()
            .user(user)
            .name(request.getName().trim())
            .photoUrl(request.getPhotoUrl())
            .experienceYears(request.getExperienceYears())
            .createdBy(adminId)
            .build();
        applySocieties(profile, request);
        applyTaggedSports(profile, request);
        applyDocuments(profile, request);

        return CoachResponse.from(coachProfileRepository.save(profile), user);
    }

    @Transactional
    public CoachResponse update(UUID id, CoachRequest request) {
        CoachProfile profile = find(id);
        User user = profile.getUser();

        profile.setName(request.getName().trim());
        profile.setPhotoUrl(request.getPhotoUrl());
        profile.setExperienceYears(request.getExperienceYears());
        // Keep the login account's display name in sync.
        userProfileRepository.findById(user.getId()).ifPresent(up -> {
            up.setRealName(request.getName().trim());
            userProfileRepository.save(up);
        });

        // Optional password reset.
        if (StringUtils.hasText(request.getPassword())) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            userRepository.save(user);
        }

        // Replace assignments, sport tags, and documents wholesale.
        applySocieties(profile, request);
        applyTaggedSports(profile, request);
        profile.getDocuments().clear();
        applyDocuments(profile, request);

        return CoachResponse.from(coachProfileRepository.save(profile), user);
    }

    /** Deactivate: suspends the login account; the coach data stays. */
    @Transactional
    public void deactivate(UUID id) {
        User user = find(id).getUser();
        user.setStatus(User.UserStatus.SUSPENDED);
        userRepository.save(user);
    }

    /** Reactivate a previously deactivated coach. */
    @Transactional
    public CoachResponse activate(UUID id) {
        CoachProfile profile = find(id);
        User user = profile.getUser();
        user.setStatus(User.UserStatus.ACTIVE);
        userRepository.save(user);
        return CoachResponse.from(profile, user);
    }

    public long countAll() {
        return coachProfileRepository.count();
    }

    /** Replace the coach's society assignments from the request's societyIds. */
    private void applySocieties(CoachProfile profile, CoachRequest request) {
        profile.getSocieties().clear();
        if (request.getSocietyIds() == null) return;
        for (UUID societyId : request.getSocietyIds()) {
            Society society = societyRepository.findByIdAndDeletedFalse(societyId)
                .orElseThrow(() -> new BadRequestException("Society not found: " + societyId));
            profile.getSocieties().add(society);
        }
    }

    /** Replace the coach's tagged society sports from the request's societySportIds. */
    private void applyTaggedSports(CoachProfile profile, CoachRequest request) {
        profile.getTaggedSports().clear();
        if (request.getSocietySportIds() == null) return;
        for (UUID sportId : request.getSocietySportIds()) {
            SocietySport sport = societySportRepository.findById(sportId)
                .orElseThrow(() -> new BadRequestException("Sport not found: " + sportId));
            // A coach can only tag sports of societies they're assigned to.
            if (sport.getSociety() == null || profile.getSocieties().stream()
                    .noneMatch(s -> s.getId().equals(sport.getSociety().getId()))) {
                throw new BadRequestException("Coach must be assigned to the sport's society first");
            }
            profile.getTaggedSports().add(sport);
        }
    }

    /** Replace the coach's certification documents from the request. */
    private void applyDocuments(CoachProfile profile, CoachRequest request) {
        if (request.getDocuments() == null) return;
        for (CoachRequest.DocumentEntry doc : request.getDocuments()) {
            profile.getDocuments().add(CoachDocument.builder()
                .coachProfile(profile)
                .name(doc.getName())
                .url(doc.getUrl())
                .build());
        }
    }

    private CoachProfile find(UUID id) {
        return coachProfileRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Coach not found"));
    }

    /**
     * Get all coaches assigned to a society with their sport assignments.
     */
    @Transactional(readOnly = true)
    public List<CoachAssignmentResponse> getCoachAssignmentsBySociety(UUID societyId) {
        Society society = societyRepository.findByIdAndDeletedFalse(societyId)
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));

        // Get all coaches that are assigned to this society
        return coachProfileRepository.findAll().stream()
            .filter(coach -> coach.getSocieties().contains(society))
            .map(coach -> {
                List<CoachAssignmentResponse.SportAssignment> sports = coach.getTaggedSports().stream()
                    .filter(s -> s.getSociety() != null && society.getId().equals(s.getSociety().getId()))
                    .map(s -> CoachAssignmentResponse.SportAssignment.builder()
                        .sportId(s.getId())
                        .sportName(s.getName())
                        .classCount(s.getClassCount())
                        .build())
                    .collect(Collectors.toList());

                return CoachAssignmentResponse.builder()
                    .coachId(coach.getId())
                    .coachName(coach.getName())
                    .societyId(society.getId())
                    .societyName(society.getName())
                    .assignedSports(sports)
                    .build();
            })
            .collect(Collectors.toList());
    }

    /**
     * Assign sports to a coach in a specific society.
     */
    @Transactional
    public CoachAssignmentResponse assignSportsToCoach(CoachSportAssignmentRequest request) {
        CoachProfile coach = find(request.getCoachId());
        Society society = societyRepository.findByIdAndDeletedFalse(request.getSocietyId())
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));

        // Verify coach is assigned to this society
        if (!coach.getSocieties().contains(society)) {
            throw new BadRequestException("Coach is not assigned to this society");
        }

        // Clear existing sport assignments for this coach in this society
        coach.getTaggedSports().removeIf(s ->
            s.getSociety() != null && society.getId().equals(s.getSociety().getId())
        );

        // Add new sport assignments
        for (UUID sportId : request.getSportIds()) {
            SocietySport sport = societySportRepository.findById(sportId)
                .orElseThrow(() -> new BadRequestException("Sport not found: " + sportId));

            if (sport.getSociety() == null || !society.getId().equals(sport.getSociety().getId())) {
                throw new BadRequestException("Sport does not belong to this society");
            }

            coach.getTaggedSports().add(sport);
        }

        coachProfileRepository.save(coach);

        // Return the updated assignments
        List<CoachAssignmentResponse.SportAssignment> sports = coach.getTaggedSports().stream()
            .filter(s -> s.getSociety() != null && society.getId().equals(s.getSociety().getId()))
            .map(s -> CoachAssignmentResponse.SportAssignment.builder()
                .sportId(s.getId())
                .sportName(s.getName())
                .classCount(s.getClassCount())
                .build())
            .collect(Collectors.toList());

        return CoachAssignmentResponse.builder()
            .coachId(coach.getId())
            .coachName(coach.getName())
            .societyId(society.getId())
            .societyName(society.getName())
            .assignedSports(sports)
            .build();
    }

    /**
     * Remove all sport assignments for a coach in a specific society.
     */
    @Transactional
    public void removeSportAssignments(UUID coachId, UUID societyId) {
        CoachProfile coach = find(coachId);
        Society society = societyRepository.findByIdAndDeletedFalse(societyId)
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));

        coach.getTaggedSports().removeIf(s ->
            s.getSociety() != null && society.getId().equals(s.getSociety().getId())
        );

        coachProfileRepository.save(coach);
    }
}
