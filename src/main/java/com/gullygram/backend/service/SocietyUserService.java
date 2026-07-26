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
            .map(SocietyCoachResponse::from)
            .toList();
    }

    /**
     * Sports supported in a society = distinct sport names across its assigned
     * coaches, each with a coach count and the caller's per-sport state.
     */
    @Transactional(readOnly = true)
    public List<SocietySportResponse> getSports(UUID societyId, UUID userId) {
        findSociety(societyId);

        // Per sport: coach count (distinct coaches) and class count (sum of each
        // coach's classes for that sport).
        Map<String, Integer> coachCountBySport = new LinkedHashMap<>();
        Map<String, Integer> classCountBySport = new LinkedHashMap<>();
        for (CoachProfile coach : coachSocietyRepository.findCoachesBySocietyId(societyId)) {
            Set<String> seen = new HashSet<>();
            for (CoachSport sport : coach.getSports()) {
                String name = sport.getSportName();
                if (seen.add(name)) {
                    coachCountBySport.merge(name, 1, Integer::sum);
                }
                classCountBySport.merge(name,
                    sport.getClassCount() != null ? sport.getClassCount() : 0, Integer::sum);
            }
        }

        // The caller's requests in this society, to derive per-sport state.
        List<EnrollmentRequest> myRequests =
            enrollmentRequestRepository.findByUserIdAndSocietyId(userId, societyId);

        List<SocietySportResponse> result = new ArrayList<>();
        coachCountBySport.forEach((sportName, count) ->
            result.add(SocietySportResponse.builder()
                .sportName(sportName)
                .coachCount(count)
                .classCount(classCountBySport.getOrDefault(sportName, 0))
                .userState(userState(myRequests, sportName))
                .build()));
        result.sort(Comparator.comparing(SocietySportResponse::getSportName));
        return result;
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

        // Sport must actually be supported here.
        boolean supported = coachSocietyRepository.findCoachesBySocietyId(societyId).stream()
            .flatMap(c -> c.getSports().stream())
            .anyMatch(s -> s.getSportName().equals(sportName));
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
        int coachCount = (int) coachSocietyRepository.findCoachesBySocietyId(societyId).stream()
            .filter(c -> c.getSports().stream().anyMatch(s -> s.getSportName().equals(sportName)))
            .count();
        return SocietySportResponse.builder()
            .sportName(sportName)
            .coachCount(coachCount)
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
