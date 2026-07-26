package com.gullygram.backend.service;

import com.gullygram.backend.config.AgeBandProperties;
import com.gullygram.backend.dto.request.EnrollmentRequestPayload;
import com.gullygram.backend.dto.response.*;
import com.gullygram.backend.entity.*;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * USER-facing society flow: browse societies, their coaches and supported
 * sports (with the caller's per-sport state), the activity log, and creating
 * demo/enroll requests.
 */
@Service
@RequiredArgsConstructor
public class SocietyUserService {

    private final SocietyRepository societyRepository;
    private final CoachSocietyRepository coachSocietyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final EnrollmentRequestRepository enrollmentRequestRepository;
    private final SocietyActivityRepository societyActivityRepository;
    private final AgeBandProperties ageBands;

    @Transactional(readOnly = true)
    public List<SocietyResponse> listSocieties() {
        return societyRepository.findByDeletedFalseOrderByNameAsc().stream()
            .map(SocietyResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public SocietyResponse getSociety(UUID societyId) {
        return SocietyResponse.from(findSociety(societyId));
    }

    @Transactional(readOnly = true)
    public List<SocietyCoachResponse> getCoaches(UUID societyId) {
        findSociety(societyId); // 404 if missing/deleted
        return coachSocietyRepository.findCoachesBySocietyId(societyId).stream()
            .map(c -> SocietyCoachResponse.from(c, societyId))
            .toList();
    }

    /**
     * Sports offered by a society (society-owned: name + logo + class count),
     * each with its coach count (coaches tagged to it) and the caller's state.
     */
    @Transactional(readOnly = true)
    public List<SocietySportResponse> getSports(UUID societyId, UUID userId) {
        Society society = findSociety(societyId);

        // Count coaches tagged to each society sport.
        Map<UUID, Integer> coachCountBySportId = new HashMap<>();
        for (CoachProfile coach : coachSocietyRepository.findCoachesBySocietyId(societyId)) {
            for (SocietySport tagged : coach.getTaggedSports()) {
                if (tagged.getSociety() != null && societyId.equals(tagged.getSociety().getId())) {
                    coachCountBySportId.merge(tagged.getId(), 1, Integer::sum);
                }
            }
        }

        List<EnrollmentRequest> myRequests =
            enrollmentRequestRepository.findByUserIdAndSocietyId(userId, societyId);

        return society.getSports().stream()
            .map(sport -> SocietySportResponse.builder()
                .id(sport.getId())
                .sportName(sport.getName())
                .logoUrl(sport.getLogoUrl())
                .coachCount(coachCountBySportId.getOrDefault(sport.getId(), 0))
                .classCount(sport.getClassCount() != null ? sport.getClassCount() : 0)
                .userState(userState(myRequests, sport.getName()))
                .build())
            .sorted(Comparator.comparing(SocietySportResponse::getSportName))
            .toList();
    }

    /** ENROLLED if any enroll request; else DEMO_REQUESTED if a pending demo; else NONE. */
    private String userState(List<EnrollmentRequest> requests, String sportName) {
        boolean enrolled = requests.stream().anyMatch(r ->
            r.getSportName().equals(sportName) && r.getType() == EnrollmentRequest.Type.ENROLL);
        if (enrolled) return "ENROLLED";
        boolean demo = requests.stream().anyMatch(r ->
            r.getSportName().equals(sportName)
                && r.getType() == EnrollmentRequest.Type.DEMO
                && r.getStatus() == EnrollmentRequest.Status.PENDING);
        return demo ? "DEMO_REQUESTED" : "NONE";
    }

    @Transactional(readOnly = true)
    public Page<SocietyActivityResponse> getActivity(UUID societyId, int page, int size) {
        findSociety(societyId);
        return societyActivityRepository
            .findBySocietyIdOrderByCreatedAtDesc(societyId, PageRequest.of(page, size))
            .map(SocietyActivityResponse::from);
    }

    @Transactional
    public SocietySportResponse createRequest(UUID userId, UUID societyId, EnrollmentRequestPayload payload) {
        Society society = findSociety(societyId);
        String sportName = payload.getSportName().trim();

        // Sport must be one the society offers.
        boolean supported = society.getSports().stream()
            .anyMatch(s -> s.getName().equals(sportName));
        if (!supported) {
            throw new BadRequestException("This sport is not offered in this society");
        }

        // Duplicate guards.
        if (payload.getType() == EnrollmentRequest.Type.ENROLL
                && enrollmentRequestRepository.existsByUserIdAndSocietyIdAndSportNameAndType(
                    userId, societyId, sportName, EnrollmentRequest.Type.ENROLL)) {
            throw new BadRequestException("You're already enrolled in this sport");
        }
        if (payload.getType() == EnrollmentRequest.Type.DEMO
                && enrollmentRequestRepository.existsByUserIdAndSocietyIdAndSportNameAndTypeAndStatus(
                    userId, societyId, sportName, EnrollmentRequest.Type.DEMO, EnrollmentRequest.Status.PENDING)) {
            throw new BadRequestException("You've already requested a demo for this sport");
        }

        // Resolve + validate members (must belong to the caller), snapshot them.
        EnrollmentRequest request = EnrollmentRequest.builder()
            .userId(userId)
            .societyId(societyId)
            .sportName(sportName)
            .type(payload.getType())
            .status(EnrollmentRequest.Status.PENDING)
            .build();

        List<String> memberNames = new ArrayList<>();
        for (UUID memberId : payload.getMemberIds()) {
            FamilyMember m = familyMemberRepository.findById(memberId)
                .orElseThrow(() -> new BadRequestException("Member not found"));
            if (!m.getUserId().equals(userId)) {
                throw new BadRequestException("A selected member does not belong to you");
            }
            request.getMembers().add(EnrollmentRequestMember.builder()
                .request(request)
                .name(m.getName())
                .age(m.getAge())
                .category(ageBands.categoryFor(m.getAge()))
                .build());
            memberNames.add(m.getName());
        }

        enrollmentRequestRepository.save(request);

        // Activity log.
        String verb = payload.getType() == EnrollmentRequest.Type.ENROLL ? "enrolled" : "requested a demo for";
        String who = memberNames.size() == 1 ? memberNames.get(0) : memberNames.size() + " members";
        societyActivityRepository.save(SocietyActivity.builder()
            .societyId(societyId)
            .userId(userId)
            .message("You " + verb + " " + sportName + " for " + who + ".")
            .build());

        // Return the updated per-sport state so the UI can refresh buttons.
        SocietySport sport = society.getSports().stream()
            .filter(s -> s.getName().equals(sportName)).findFirst().orElse(null);
        int coachCount = (int) coachSocietyRepository.findCoachesBySocietyId(societyId).stream()
            .filter(c -> c.getTaggedSports().stream().anyMatch(s -> s.getName().equals(sportName)
                && s.getSociety() != null && societyId.equals(s.getSociety().getId())))
            .count();
        return SocietySportResponse.builder()
            .id(sport != null ? sport.getId() : null)
            .sportName(sportName)
            .logoUrl(sport != null ? sport.getLogoUrl() : null)
            .coachCount(coachCount)
            .classCount(sport != null && sport.getClassCount() != null ? sport.getClassCount() : 0)
            .userState(userState(
                enrollmentRequestRepository.findByUserIdAndSocietyId(userId, societyId), sportName))
            .build();
    }

    /**
     * The caller's "active players" in this society = distinct member names
     * across their ENROLL requests (across all sports).
     */
    @Transactional(readOnly = true)
    public int activePlayers(UUID userId, UUID societyId) {
        findSociety(societyId);
        Set<String> players = new HashSet<>();
        for (EnrollmentRequest r : enrollmentRequestRepository.findByUserIdAndSocietyId(userId, societyId)) {
            if (r.getType() == EnrollmentRequest.Type.ENROLL) {
                r.getMembers().forEach(m -> players.add(m.getName().toLowerCase()));
            }
        }
        return players.size();
    }

    private Society findSociety(UUID societyId) {
        return societyRepository.findByIdAndDeletedFalse(societyId)
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));
    }
}
